# TARJA MUSE 1.0.0 — Flutter foundation

Experimental side-by-side Android package com.tarjamp.muse.next. The original 0.50.0 branch and package are unchanged. Existing Java/Kotlin audio service, BASS/BASSmix and DSP source files are copied into the Flutter Android host at build time. The launcher is Flutter, not a reskin of the old UI. The legacy activity remains available for advanced features until migrated.

Initial Flutter screens: local tracks, folder groups, search, now playing, mini player and settings entry. The platform channel provides real playback, queue selection, seek, track art and state. No media engine change. Separate package means permissions, settings, playlists and history are independent. Not yet a complete migration; advanced UI, interactive gestures, design editor and full testing remain.

Build uses the separate Flutter APK GitHub workflow. BASS downloads must be present for arm64; no silent fallback at build time. Verify package, version and signing before uploading artifact.
