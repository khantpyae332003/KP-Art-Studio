# Feature parity inventory 2026-11-29.1

Public Android/iOS, web editor, AI and Help Center landing pages returned HTTP 200 on 2026-11-29. The workflow audit is incomplete. Entries labeled `spec` are project capabilities. Entries linked to a product family still need individual platform and entitlement verification. Web PDF/batch requirements remain in scope. AI availability can depend on account, credits or subscription. Cloud and on-device AI are counted separately; account/login, public social networking, messaging and location sharing are excluded.

- [Mobile app](https://picsart.com/apps/picsart-photo-studio/)
- [Web editor](https://picsart.com/photo-editor/)
- [AI tools](https://picsart.com/ai/)
- [Help Center](https://support.picsart.com/)

The fixed denominator includes every inventoried editing row, including unavailable and untested rows. Core contains 315 rows. Overall contains 364 rows and adds video, on-device AI and optional cloud editing. These metrics measure this inventory and are provisional until the full reference audit.

| Scope | Implemented | Verified |
|---|---:|---:|
| Core editor | 69/315 (21.90%) | 20/315 (6.35%) |
| Overall editor | 69/364 (18.96%) | 20/364 (5.49%) |

[Machine-readable inventory](feature-parity.json) includes acceptance criteria, implementation files, prerequisites and evidence.

| ID | Category | Feature | Source | Gate | Delivery | Status | QA |
|---|---|---|---|---|---|---|---|
| PRO-01 | Projects | Blank canvas | spec | G1 | offline | VERIFIED | QA-07 |
| PRO-02 | Projects | Recent projects | spec | G1 | offline | IMPLEMENTED | QA-07 |
| PRO-03 | Projects | Rename | spec | G1 | offline | IMPLEMENTED | QA-07 |
| PRO-04 | Projects | Atomic autosave | spec | G1 | offline | VERIFIED | QA-07 |
| PRO-05 | Projects | Editable ZIP backup | spec | G1 | offline | VERIFIED | QA-07 |
| PRO-06 | Projects | Archive safety | spec | G1 | offline | VERIFIED | QA-07 |
| PM-01 | Projects | Project thumbnails | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-02 | Projects | Duplicate project | spec | G1 | offline | VERIFIED | QA-07 |
| PM-03 | Projects | Search projects | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-04 | Projects | Sort options | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-05 | Projects | Trash recovery | spec | G1 | offline | VERIFIED | QA-07 |
| PM-06 | Projects | Project data deletion | spec | G1 | offline | VERIFIED | QA-07 |
| PM-07 | Projects | Relink missing assets | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-08 | Projects | Schema migration | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-09 | Projects | Crash recovery | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-10 | Projects | Quota management | spec | G1 | offline | NOT_STARTED | QA-07 |
| PM-11 | Projects | Configurable blank dimensions | spec | G1 | offline | NOT_STARTED | QA-07 |
| CAN-01 | Canvas | Pinch zoom | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-02 | Canvas | Pan | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-03 | Canvas | Fit | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-04 | Canvas | Layer hit-testing | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-05 | Canvas | Drag layer | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-06 | Canvas | Preset layer scaling | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-07 | Canvas | Arbitrary angle | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-08 | Canvas | 90° rotation | mobile | G1 | offline | VERIFIED | QA-03 |
| CAN-09 | Canvas | Horizontal flip | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| CAN-10 | Canvas | Fixed-ratio crop | mobile | G1 | offline | IMPLEMENTED | QA-03 |
| GEO-01 | Canvas | Resize handles | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-02 | Canvas | Alignment and distribution | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-03 | Canvas | Snap and guides | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-04 | Canvas | Grid and ruler | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-05 | Canvas | Vertical flip | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-06 | Canvas | Free crop | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-07 | Canvas | Custom ratio crop | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-08 | Canvas | Shape crop | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-09 | Canvas | Output resize by pixels or percentage | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-10 | Canvas | Straighten | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-11 | Canvas | Perspective | mobile | G2 | offline | NOT_STARTED | QA-03 |
| GEO-12 | Canvas | Skew | mobile | G2 | offline | NOT_STARTED | QA-03 |
| LAY-01 | Layers | Photo layers | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-02 | Layers | Text layers | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-03 | Layers | Stroke layers | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-04 | Layers | Rename layer | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-05 | Layers | Reorder layer | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-06 | Layers | Duplicate layer | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-07 | Layers | Delete layer | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-08 | Layers | Lock layer | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-09 | Layers | Hide layer | spec | G1 | offline | VERIFIED | QA-04 |
| LAY-10 | Layers | Opacity | spec | G1 | offline | VERIFIED | QA-04 |
| LAY-11 | Layers | Normal blend | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-12 | Layers | Screen blend | spec | G1 | offline | IMPLEMENTED | QA-04 |
| LAY-13 | Layers | Multiply blend | spec | G1 | offline | VERIFIED | QA-04 |
| LC-01 | Layers | Shape layer | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-02 | Layers | Sticker layer | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-03 | Layers | Background layer | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-04 | Layers | Adjustment layer | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-05 | Layers | Mask layer | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-06 | Layers | Group layers | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-07 | Layers | Ungroup layers | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-08 | Layers | Merge layers | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-09 | Layers | Flatten layers | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-10 | Layers | Clipping layers | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-11 | Layers | Overlay blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-12 | Layers | Darken blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-13 | Layers | Lighten blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-14 | Layers | Difference blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-15 | Layers | Add blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-16 | Layers | Exclusion blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-17 | Layers | Soft Light blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-18 | Layers | Hard Light blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-19 | Layers | Color Dodge blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-20 | Layers | Color Burn blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-21 | Layers | Subtract blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-22 | Layers | Hue blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-23 | Layers | Saturation blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-24 | Layers | Color blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| LC-25 | Layers | Luminosity blend | spec | G2 | offline | NOT_STARTED | QA-04 |
| HIS-01 | History | Undo | spec | G1 | offline | VERIFIED | QA-06 |
| HIS-02 | History | Redo | spec | G1 | offline | VERIFIED | QA-06 |
| HIS-03 | History | Invalidate redo after new edit | spec | G1 | offline | IMPLEMENTED | QA-06 |
| HIS-04 | History | Group slider interactions | spec | G1 | offline | IMPLEMENTED | QA-06 |
| HIS-05 | History | Cancel slider | spec | G1 | offline | IMPLEMENTED | QA-06 |
| HIS-06 | History | Photo adjustment comparison | spec | G1 | offline | IMPLEMENTED | QA-06 |
| HM-01 | History | 100-operation memory benchmark | spec | G6 | offline | NOT_STARTED | QA-06 |
| HM-02 | History | Full-document comparison | spec | G6 | offline | NOT_STARTED | QA-06 |
| HM-03 | History | Persistent history | spec | G6 | offline | NOT_STARTED | QA-06 |
| IMG-01 | Photo | PNG import | mobile | G1 | offline | VERIFIED | QA-02 |
| IMG-02 | Photo | JPEG import | mobile | G1 | offline | IMPLEMENTED | QA-02 |
| IMG-03 | Photo | WebP import | mobile | G1 | offline | IMPLEMENTED | QA-02 |
| IMG-04 | Photo | Preserve original bytes | mobile | G1 | offline | IMPLEMENTED | QA-02 |
| IMG-05 | Photo | EXIF orientation | mobile | G1 | offline | IMPLEMENTED | QA-02 |
| COL-01 | Color | Brightness | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-02 | Color | Contrast | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-03 | Color | Saturation | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-04 | Color | Reset adjustment | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-05 | Color | Mono filter | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-06 | Color | Vivid filter | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-07 | Color | Warm filter | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| COL-08 | Color | Invert filter | mobile | G2 | offline | IMPLEMENTED | QA-05 |
| ADV-01 | Color | Exposure | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-02 | Color | Vibrance | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-03 | Color | Temperature | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-04 | Color | Tint | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-05 | Color | Highlights | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-06 | Color | Shadows | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-07 | Color | Whites | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-08 | Color | Blacks | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-09 | Color | Gamma | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-10 | Color | Clarity | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-11 | Color | Sharpness | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-12 | Color | Texture | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-13 | Color | Dehaze | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-14 | Color | Fade | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-15 | Color | Vignette | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-16 | Color | Grain | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-17 | Color | Hue | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-18 | Color | Curves | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-19 | Color | Levels | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-20 | Color | HSL | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-21 | Color | Split tone | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-22 | Color | White balance | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-23 | Color | Color balance | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-24 | Color | Selective color | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-25 | Color | Histogram | mobile | G2 | offline | NOT_STARTED | QA-05 |
| ADV-26 | Color | Clipping indicators | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-01 | Effects | Live filter thumbnails | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-02 | Effects | Filter intensity | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-03 | Effects | Stack filters | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-04 | Effects | Selective filter mask | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-05 | Effects | Favorite filters | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-06 | Effects | Custom filter presets | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-07 | Effects | Natural tone | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-08 | Effects | Cinematic effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-09 | Effects | Vintage effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-10 | Effects | Retro effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-11 | Effects | Film effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-12 | Effects | Pastel effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-13 | Effects | HDR-style effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-14 | Effects | Neon effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-15 | Effects | Cyberpunk effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-16 | Effects | Glitch effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-17 | Effects | Sketch effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-18 | Effects | Painting effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-19 | Effects | Comic effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-20 | Effects | Cartoon-style effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-21 | Effects | Duotone | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-22 | Effects | Gradient effect | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-23 | Effects | Blur | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-24 | Effects | Motion blur | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-25 | Effects | Bokeh | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-26 | Effects | Light leaks | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-27 | Effects | Chromatic aberration | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-28 | Effects | Halftone | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-29 | Effects | Pixel art | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FX-30 | Effects | Distortion | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-01 | Cleanup | Clone stamp | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-02 | Cleanup | Healing | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-03 | Cleanup | Dust cleanup | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-04 | Cleanup | Color replacement | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-05 | Cleanup | Pixelation | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-06 | Cleanup | Red-eye correction | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-07 | Cleanup | Noise reduction | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-08 | Cleanup | Old photo restoration | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-09 | Cleanup | Selective sharpening | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-10 | Cleanup | Deblur | mobile | G2 | offline | NOT_STARTED | QA-05 |
| FIX-11 | Cleanup | Portrait background blur | mobile | G2 | offline | NOT_STARTED | QA-05 |
| TXT-01 | Typography | Multiple editable text boxes | mobile | G2 | offline | IMPLEMENTED | QA-08 |
| TXT-02 | Typography | Text wrapping | mobile | G2 | offline | IMPLEMENTED | QA-08 |
| TXT-03 | Typography | Myanmar Unicode shaping | mobile | G2 | offline | IMPLEMENTED | QA-08 |
| TXT-04 | Typography | Thai shaping | mobile | G2 | offline | IMPLEMENTED | QA-08 |
| TXT-05 | Typography | English shaping | mobile | G2 | offline | IMPLEMENTED | QA-08 |
| TYPE-01 | Typography | Font selection | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-02 | Typography | Import fonts | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-03 | Typography | Text size control | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-04 | Typography | Font weight | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-05 | Typography | Italic | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-06 | Typography | Underline | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-07 | Typography | Strikethrough | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-08 | Typography | Alignment | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-09 | Typography | Line spacing | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-10 | Typography | Letter spacing | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-11 | Typography | Text color | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-12 | Typography | Text gradient | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-13 | Typography | Outline | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-14 | Typography | Configurable shadow | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-15 | Typography | Text glow | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-16 | Typography | Text background | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-17 | Typography | Text on a path | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-18 | Typography | Typography presets | mobile | G2 | offline | NOT_STARTED | QA-08 |
| TYPE-19 | Typography | Text masks | mobile | G2 | offline | NOT_STARTED | QA-08 |
| PEN-01 | Drawing | White pen stroke | spec | G2 | offline | IMPLEMENTED | QA-09 |
| DRAW-01 | Drawing | Pencil | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-02 | Drawing | Marker | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-03 | Drawing | Ink brush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-04 | Drawing | Airbrush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-05 | Drawing | Soft brush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-06 | Drawing | Hard brush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-07 | Drawing | Watercolor | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-08 | Drawing | Chalk | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-09 | Drawing | Neon brush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-10 | Drawing | Texture brush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-11 | Drawing | Pattern brush | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-12 | Drawing | Eraser | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-13 | Drawing | Pressure | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-14 | Drawing | Thickness control | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-15 | Drawing | Brush opacity | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-16 | Drawing | Hardness | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-17 | Drawing | Flow | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-18 | Drawing | Smoothing | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-19 | Drawing | Color wheel | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-20 | Drawing | Numeric color | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-21 | Drawing | Eyedropper | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-22 | Drawing | Palette | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-23 | Drawing | Gradient fill | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-24 | Drawing | Bucket fill | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-25 | Drawing | Symmetry | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-26 | Drawing | Line shape | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-27 | Drawing | Rectangle | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-28 | Drawing | Rounded rectangle | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-29 | Drawing | Circle | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-30 | Drawing | Ellipse | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-31 | Drawing | Polygon | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-32 | Drawing | Star | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-33 | Drawing | Arrow | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-34 | Drawing | Bézier path | mobile | G2 | offline | NOT_STARTED | QA-09 |
| DRAW-35 | Drawing | Shape fill and stroke | mobile | G2 | offline | NOT_STARTED | QA-09 |
| MASK-01 | Masks | Manual mask eraser | mobile | G2 | offline | VERIFIED | QA-10 |
| MASK-02 | Masks | Restore mask | mobile | G2 | offline | VERIFIED | QA-10 |
| MASK-03 | Masks | Lasso | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-04 | Masks | Geometric selection | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-05 | Masks | Color selection | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-06 | Masks | Invert selection | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-07 | Masks | Add selection | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-08 | Masks | Subtract selection | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-09 | Masks | Feather | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-10 | Masks | Edge refine | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-11 | Masks | Chroma key | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-12 | Masks | Solid background replacement | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-13 | Masks | Gradient background replacement | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-14 | Masks | Photo background replacement | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-15 | Masks | Texture background replacement | mobile | G2 | offline | NOT_STARTED | QA-10 |
| MASK-16 | Masks | Blurred background replacement | mobile | G2 | offline | NOT_STARTED | QA-10 |
| STU-01 | Studio | Grid collage | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-02 | Studio | Freestyle collage | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-03 | Studio | Scrapbook | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-04 | Studio | Photo strip | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-05 | Studio | Adjust collage gaps | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-06 | Studio | Adjust borders | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-07 | Studio | Adjust rounding | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-08 | Studio | Swap slots | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-09 | Studio | Independent slot crop | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-10 | Studio | Editable templates | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-11 | Studio | Social post layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-12 | Studio | Story layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-13 | Studio | Banner layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-14 | Studio | Profile art | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-15 | Studio | Thumbnail layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-16 | Studio | Poster layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-17 | Studio | Flyer layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-18 | Studio | Business card | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-19 | Studio | Invitation layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-20 | Studio | Product showcase | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-21 | Studio | Logo layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-22 | Studio | Wallpaper | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-23 | Studio | Meme | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-24 | Studio | Album layout | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-25 | Studio | Sticker library | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-26 | Studio | Sticker import | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-27 | Studio | Asset search | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-28 | Studio | Asset favorites | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-29 | Studio | Local asset packs | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-30 | Studio | Frames and borders | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-31 | Studio | Patterns and textures | mobile | G3 | offline | NOT_STARTED | QA-11 |
| STU-32 | Studio | Light overlays | mobile | G3 | offline | NOT_STARTED | QA-11 |
| BAT-01 | Batch | Image resize tool | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-02 | Batch | Image compressor | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-03 | Batch | Format conversion tool | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-04 | Batch | Contact sheet | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-05 | Batch | Image to PDF | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-06 | Batch | PDF page to image | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-07 | Batch | Batch resize | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-08 | Batch | Batch compression | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-09 | Batch | Batch conversion | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-10 | Batch | Batch filters | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-11 | Batch | Per-item results | web | G3 | offline | NOT_STARTED | QA-12 |
| BAT-12 | Batch | Batch cancellation | web | G3 | offline | NOT_STARTED | QA-12 |
| OUT-01 | Export | PNG export with alpha | spec | G1 | offline | VERIFIED | QA-16 |
| OUT-02 | Export | JPEG export | spec | G1 | offline | IMPLEMENTED | QA-16 |
| OUT-03 | Export | WebP export | spec | G1 | offline | IMPLEMENTED | QA-16 |
| OUT-04 | Export | Strip source location metadata from flattened exports | spec | G1 | offline | IMPLEMENTED | QA-16 |
| EX-01 | Export | Export PDF | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-02 | Export | Export vector SVG | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-03 | Export | Export dimensions | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-04 | Export | Compression control | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-05 | Export | Share sheet | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-06 | Export | Progress and cancellation | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-07 | Export | Large tiled rendering | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-08 | Export | HDR color management | spec | G3 | offline | NOT_STARTED | QA-16 |
| EX-09 | Export | Failed write cleanup | spec | G3 | offline | NOT_STARTED | QA-16 |
| OFF-01 | Offline | Offline cold launch without account | spec | G1 | offline | VERIFIED | QA-13 |
| OFF-02 | Offline | Core app without Internet permission | spec | G1 | offline | VERIFIED | QA-13 |
| OFF-03 | Offline | No mandatory model | spec | G1 | offline | VERIFIED | QA-13 |
| LOC-01 | Localization | English UI | spec | G6 | offline | IMPLEMENTED | QA-19 |
| LOC-02 | Localization | Burmese UI | spec | G6 | offline | IMPLEMENTED | QA-19 |
| LOC-03 | Localization | Thai UI | spec | G6 | offline | IMPLEMENTED | QA-19 |
| QA-01 | Quality | In-app language choice | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-02 | Quality | TalkBack usability | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-03 | Quality | Large text scaling | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-04 | Quality | Android 15 system bar and cutout coverage | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-05 | Quality | Keyboard insets | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-06 | Quality | Landscape editor | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-07 | Quality | Low memory recovery | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-08 | Quality | Large image benchmarks | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-09 | Quality | Clean installation and upgrade | spec | G6 | offline | NOT_STARTED | QA-19 |
| QA-10 | Quality | Storage exhaustion recovery | spec | G6 | offline | NOT_STARTED | QA-19 |
| AI-01 | On-device AI | Foreground segmentation | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-02 | On-device AI | Object segmentation | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-03 | On-device AI | Inpainting | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-04 | On-device AI | Denoise inference | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-05 | On-device AI | Super-resolution | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-06 | On-device AI | Colorization | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-07 | On-device AI | OCR | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-08 | On-device AI | Smart crop | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-09 | On-device AI | Auto color correction | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-10 | On-device AI | Style transfer | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-11 | On-device AI | Outpainting | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-12 | On-device AI | Prompt-based edits | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-13 | On-device AI | Text to image | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-14 | On-device AI | Image to image | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-15 | On-device AI | Generated backgrounds | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-16 | On-device AI | Generated stickers | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-17 | On-device AI | Model management and checksum verification | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-18 | On-device AI | CPU fallback | ai | G4 | optional model | NOT_STARTED | QA-14 |
| AI-19 | On-device AI | Model cancellation | ai | G4 | optional model | NOT_STARTED | QA-14 |
| VID-01 | Video | Video import | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-02 | Video | Timeline | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-03 | Video | Scrubbing and seeking | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-04 | Video | Trim | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-05 | Video | Split | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-06 | Video | Merge | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-07 | Video | Video crop | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-08 | Video | Video resize | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-09 | Video | Video rotate | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-10 | Video | Video flip | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-11 | Video | Speed | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-12 | Video | Freeze frame | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-13 | Video | Reverse | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-14 | Video | Video filters | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-15 | Video | Text overlays | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-16 | Video | Sticker overlays | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-17 | Video | Transitions | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-18 | Video | Background audio | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-19 | Video | Volume and fades | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-20 | Video | Voice recording | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-21 | Video | Subtitles | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-22 | Video | Video collage | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-23 | Video | Video thumbnails | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-24 | Video | Playable MP4 | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-25 | Video | Cancellation | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-26 | Video | Automatic transcription | mobile | G5 | offline | NOT_STARTED | QA-15 |
| VID-27 | Video | Object tracking | mobile | G5 | offline | NOT_STARTED | QA-15 |
| CLOUD-01 | Optional cloud editing | Cloud image generation | ai | G4 | optional online | NOT_STARTED | QA-14 |
| CLOUD-02 | Optional cloud editing | Cloud video generation | ai | G4 | optional online | NOT_STARTED | QA-14 |
| CLOUD-03 | Optional cloud editing | Cloud audio generation | ai | G4 | optional online | NOT_STARTED | QA-14 |
