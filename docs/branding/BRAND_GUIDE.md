# WatchIt Brand Identity & Asset Guide

## Brand Overview
**WatchIt** is a next-generation multiplatform streaming and video player hub with built-in ad shielding, privacy protection, and a sleek cyber aesthetic.

---

## The Logo Mark: "Cyber Play & Prism W"
The logo combines a geometric letter **"W"** with a centered, forward-pointing **Play chevron (▶)**:
- **Left Wing**: Electric Cyber Cyan (`#00FFFF` → `#00E5FF` → `#0284C7`), symbolizing speed, technology, and clarity.
- **Center Play Core**: Radiant gradient (`#00F5FF` → `#A855F7` → `#EC4899`), highlighting active playback, streaming energy, and media exploration.
- **Right Wing**: Vivid Neon Violet/Purple (`#E879F9` → `#A855F7` → `#581C87`), symbolizing depth, luxury, and premium capabilities.
- **Launcher Canvas**: Deep obsidian squircle (`#0A0A12`) with subtle cyber-rim lighting and ambient radial glow.

---

## Palette Codes
| Token | Hex | Role |
| :--- | :--- | :--- |
| **Cyber Cyan** | `#00E5FF` | Primary Brand Accent / Left Wing |
| **Cyan Highlight** | `#00FFFF` | Specular & Gradient Apex |
| **Neon Purple** | `#A855F7` | Secondary Brand Accent / Right Wing |
| **Electric Magenta** | `#EC4899` | Play Core Forward Edge |
| **Midnight Obsidian**| `#08080C` / `#0A0A12` | App Icon Base & Surface |
| **Cyber Border** | `#262638` | Container Stroke & Grid Lines |

---

## Asset Locations in Codebase

### 1. Vector Master Assets
- `docs/branding/watchit_logo.svg` - Master vector glyph (transparent background)
- `docs/branding/app_icon_squircle.svg` - Master vector icon (squircle background)
- `docs/branding/app_icon_round.svg` - Master vector icon (round badge)

### 2. High-Resolution Renders
- `docs/branding/app_icon_1024.png` - 1024×1024 px App Store & Master PNG
- `docs/branding/watchit_logo_512.png` - 512×512 px Transparent PNG
- `docs/branding/ai_concept_render_1024.png` - 1024×1024 px 3D Glassmorphic concept render

### 3. In-App Compose Integration
- `shared/src/com/ayoubzulfiqar/watchit/presentation/theme/CyberIcons.kt` - `CyberIcons.Logo` (Pure Compose `ImageVector` with linear gradients)
- `shared/composeResources/drawable/ic_watchit_logo.xml` - Compose Vector Drawable
- `shared/composeResources/drawable/app_logo.png` - Standalone Logo PNG
- `shared/composeResources/drawable/app_icon.png` - App Icon PNG
- `shared/src/com/ayoubzulfiqar/watchit/presentation/screens/home/HomeScreen.kt` - Rendered in `TopAppBar` header beside `"WATCHIT PRO"`

### 4. Platform Launcher Icons
- **Android Adaptive Icon**:
  - `androidApp/res/drawable/ic_launcher_background.xml` (Obsidian cyber grid)
  - `androidApp/res/drawable-v24/ic_launcher_foreground.xml` (Vector Prism W within 66dp safe zone)
  - `androidApp/res/mipmap-{mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi}/` (Standard and round PNG mipmaps)
- **iOS App Icon**:
  - `iosApp/src/Assets.xcassets/AppIcon.appiconset/app-icon-1024.png` (1024×1024 App Store ready)
- **Desktop (JVM) Window**:
  - `desktopApp/src/main.kt` - Configured as `icon = rememberVectorPainter(CyberIcons.Logo)` on the `Window` instance.
