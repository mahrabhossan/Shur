package com.example.core.state

import com.example.core.model.Track

enum class IdentifyStatus {
    IDLE,
    LISTENING,
    MATCHING,
    PERMISSION_REQUIRED,
    MATCHED,
    NOT_FOUND,
    EMPTY_LIBRARY
}

data class IdentifyState(
    val status: IdentifyStatus = IdentifyStatus.IDLE,
    val matchedTrack: Track? = null,
    val audioLevel: Float = 0f,
    val matchConfidence: Float = 0f,
    val alignedHits: Int = 0,
    val matchOffsetSeconds: Int = 0,
    val indexedTrackCount: Int = 0,
    val totalTrackCount: Int = 0,
    val isIndexing: Boolean = false
)
