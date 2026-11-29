# Alpha 02 limits

- Projects use an edge limit of 4096 px and support up to 32 layers. Source files are bounded at 64 MiB and 120 MP each. Large exports can exceed the Android app heap.
- Preview uses proxies. Multiply requires Android 10+. The Android 8.0–8.1 fallback uses BitmapFactory and does not apply EXIF orientation.
- Undo and redo are session-local. Backups contain the currently referenced sources and may include their embedded metadata. Discarded source assets are retained locally.
- Crop uses fixed centered ratios. Cutouts offer fixed-width erase and restore brushes. Drawing initially supports a white pen with one stroke per layer. Collage, asset packs, AI and video remain pending.
- UI follows the Android system language. Human translation review, TalkBack, high text scaling and physical-device checks remain pending.
