# 1.2.0 / stability checkpoint
- User-supplied original icon artwork resized to 128px WebP, no baked-in rounding. Default portrait, optional alternate through Android launcher aliases.
- Playback identity and progress split: catalog listens only to track identity, player progress has a dedicated listener. No shared Hero, combined route transition, or crossfading artwork.
- Old native activity remains in source for migration, but no Flutter navigation or notification opens it. EQ, common DSP, repeat/shuffle, queue controls are connected to the existing native service. BASS engine itself untouched.
- Gestures are discrete, not yet interactive physical transitions. Motion intentionally disabled for stabilization. The full design/layout editor, smart wave, remaining settings and full performance testing remain open.
