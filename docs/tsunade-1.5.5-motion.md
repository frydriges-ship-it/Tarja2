# TsunaDE 1.5.5 — motion and visual continuity

User reference: supplied Poweramp recording, observed lyric text entering and leaving the viewport with gradual opacity/position and stable surrounding chrome. No copying of Poweramp visuals or assets.

- Poster: full-bleed aspect-preserving crop, anchored at top; blend into accent over lower 47%. No independent solid toolbar or duplicate name.
- Library: stationary measured RecyclerView and hero, one reveal coordinate, render-node offsets rather than full remeasure on scroll. Gallery vertical gesture taken explicitly via raw screen coordinates. Horizontal gallery remains native. Header fling transfers residual distance to list.
- Text: edge-position interpolation with damped spatial overshoot, no timer or animation allocation per recycled row.
- Navigation: stationary chrome, bounded depth dissolve instead of flying screen cards; no detached artwork overlays on sections.
- Transport: play/pause morph from one shape into two bars; separate damped button scale, no opacity loss.
- Tsunami: centered enlarged portal with artwork inside, large centered play on idle/paused; unchanged stop and queue ownership.
- Data: same package, same signature and preference/database schema.

Acceptance: media-library edge reveal at multiple velocities; full artist poster under status bar without gap; header can remain partially expanded, collapse after fast swipe, expand again; carousel owns horizontal drag; navigation no card flyout; Play/Pause stable on repeated taps; Tsunami idle, playing, pause, Stop; emulator smoke plus actual phone visual/frame pacing still required.

## 1.5.6 follow-up
First UI smoke on 1.5.5 installed and launched but did not navigate to the collection after tapping the bottom cue. Move the cue above the queue/selection strip, use native ScrollView smoothScrollTo, and stop offscreen portal rendering. The Play resting pose now uses one path, avoiding a seam between the morph's two polygons.
