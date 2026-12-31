Shur

An Android music player for students. It plays the music on your phone offline, helps you focus while studying, and lets you change how it looks.

Screenshots
<table align="center">
  <tr>
    <th>Library</th>
    <th>Now Playing</th>
    <th>Themes</th>
  </tr>
  <tr>
    <td valign="top"><img src="https://github.com/user-attachments/assets/656ed990-bd33-41d4-a1f0-c49bed466b70" width="240" alt="Library"></td>
    <td valign="top"><img src="https://github.com/user-attachments/assets/2974f1c7-da81-4be4-bd13-0f6907124331" width="240" alt="Now Playing"></td>
    <td valign="top"><img src="https://github.com/user-attachments/assets/2bd069b2-23af-446f-9714-1635144a5543" width="240" alt="Themes"></td>
  </tr>
</table>

Features

Offline

Plays local songs with background playback and notification controls
Sorting, favorites and playlists
Focus mode with a study timer and calm queue
“Play similar” based on tempo and energy
Song identification for tracks already in your library
Listening and study stats
Playback speed and sleep timer

Online

Search and stream audio from YouTube (for personal learning)
Synced lyrics from LRCLIB, when available

Themes

Dot Matrix, Bold Poster, Retro Vinyl and Warm Paper, each with color presets
Create a theme from a text description with Gemini
How song identification works
The audio is turned into a spectrogram using FFT.
Only the strongest peaks are kept.
Pairs of peaks become hashes.
A song matches when many hashes agree on the same time offset.

It only recognizes songs that are on your phone.

Built with

Kotlin, Jetpack Compose, Media3, NewPipe Extractor, LRCLIB and Firebase AI Logic. The designs were made with Google Stitch, and the app was built with help from Google AI Studio.

Build it yourself
Clone this repository and open it in Android Studio.
Use JDK 17.
For AI themes, add your own Firebase project and google-services.json.
Run the app on an Android phone.
Disclaimer

This is a student project made for learning. It is not affiliated with or endorsed by YouTube or Google. Online streaming may stop working at any time, and you are responsible for following the terms of the services you use.

License

Released under the GPL-3.0 license. See LICENSE.

Credits
NewPipe Extractor (GPL-3.0)
LRCLIB
