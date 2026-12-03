# HubSync Stage 7 — Visual controls and capture reliability

- Added independent `openOpacity` and `idleOpacity` settings; both persist and are exported/imported with the existing settings registry.
- Applied open opacity to OPEN/PEEK/DROP shelf states and idle opacity to BAR state.
- Made the panel opacity slider update both solid and gradient panel colors.
- Added a closed-shelf sample to the settings preview and enlarged the expanded preview.
- Implemented a genuinely light `day` preset and light settings background.
- Increased settings helper text readability and removed a duplicate language label.
- Reordered the three-dot menu, added icon-like glyphs, and moved Settings to the last position.
- Increased the sequential clipboard FIFO queue capacity from 64 to 256.

Build target: 1.0.4 (331).
