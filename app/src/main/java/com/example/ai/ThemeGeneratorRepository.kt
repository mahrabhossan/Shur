package com.example.ai

import android.util.Log
import com.example.core.model.CustomThemeJsonEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "ThemeGeneratorRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Generates custom Shur themes via Firebase AI Logic (Gemini) returning strict raw JSON only.
 * Uses lazy initialization, streaming responses, and split-timeout failover from
 * gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL).
 */
class ThemeGeneratorRepository {

    private val themeSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short 2 to 3 word theme name"),
            "description" to Schema.string(description = "Brief 3 to 5 word description"),
            "isDark" to Schema.boolean(description = "True for dark themes, false for light themes"),
            "surface" to Schema.string(description = "Main background hex color (#RRGGBB)"),
            "surfaceContainer" to Schema.string(description = "Card background hex color (#RRGGBB)"),
            "onSurface" to Schema.string(description = "Primary text hex color (#RRGGBB) with >= 4.5:1 contrast on surface and surfaceContainer"),
            "onSurfaceVariant" to Schema.string(description = "Secondary text hex color (#RRGGBB) with >= 3.5:1 contrast on surface"),
            "accent" to Schema.string(description = "Button/accent hex color (#RRGGBB)"),
            "onAccent" to Schema.string(description = "Text hex color (#RRGGBB) on accent with >= 4.5:1 contrast"),
            "outline" to Schema.string(description = "Subtle border hex color (#RRGGBB)"),
            "font" to Schema.enumeration(
                values = CustomThemeJsonEngine.ALLOWED_FONT_KEYS,
                description = "Exactly one bundled font role"
            ),
            "cornerRadiusDp" to Schema.integer(description = "Card corner radius integer from 0 to 28")
        )
    )

    private val systemRules = content {
        text(
            """
            You design minimalist flat themes for a music player app.
            Return ONLY raw JSON matching the schema — no markdown, no explanation.
            CRITICAL accessibility rules:
            - onSurface vs surface contrast ratio MUST be at least 4.5:1.
            - onSurface vs surfaceContainer contrast ratio MUST be at least 4.5:1.
            - onAccent vs accent contrast ratio MUST be at least 4.5:1.
            - onSurfaceVariant vs surface contrast ratio MUST be at least 3.5:1.
            - Every color MUST be a 6-digit hex string formatted as #RRGGBB.
            - Choose exactly one bundled font from: ${CustomThemeJsonEngine.ALLOWED_FONT_KEYS.joinToString(", ")}.
            - Choose cornerRadiusDp as an integer between 0 and 28.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = themeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemRules
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemRules
        )
    }

    suspend fun generateThemeJson(prompt: String): String = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Describe the theme first." }

        runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Create a cohesive music player theme inspired by: $cleanPrompt"
            ).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }
}
