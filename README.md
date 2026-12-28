<p align="center">
  <img src="design/playstore_icon_512.png" alt="QR Wallet Icon" width="112" />
</p>

<h1 align="center">QR Wallet</h1>

<p align="center">
  A fast, lightweight, 100% offline Android app to create, customize, scan, organize, and display all your QR codes — complete with adaptive home-screen widgets and a built-in Recycle Bin.
</p>

<p align="center">
  <img alt="Version" src="https://img.shields.io/badge/version-1.2.0-0E5E73" />
  <img alt="Android" src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-3DDC84" />
  <img alt="APK Size" src="https://img.shields.io/badge/universal%20APK-~2.4%20MB-FFC107" />
  <img alt="Offline First" src="https://img.shields.io/badge/privacy-100%25%20offline-06303B" />
</p>

---

## Why QR Wallet?

Most QR apps are cluttered with ads, trackers, or require an internet connection just to pull up a payment code. **QR Wallet** keeps every QR code privately on your phone, opens in a split second, stays scannable at maximum brightness, and fits in a tiny **~2.4 MB** universal APK.

## Screenshots

> _Illustrative UI previews matching v1.1.0 design — replace with live device captures anytime._

| Home Grid | Full Screen (Set Amount) | Create & Customize | Home-Screen Widgets |
| :---: | :---: | :---: | :---: |
| <img src="design/screenshots/home.jpg" alt="Home Screen" width="220" /> | <img src="design/screenshots/detail_dynamic_upi.jpg" alt="Dynamic UPI Detail Screen" width="220" /> | <img src="design/screenshots/create_edit.jpg" alt="Create QR Screen" width="220" /> | <img src="design/screenshots/widgets_and_bin.jpg" alt="Home-Screen Widgets" width="220" /> |

## Features

### Create QR Codes for Everything
Pick what your QR is **For** and enter only the essentials:
- **UPI Payments** — Enter a UPI ID, payee name, optional amount, and note (or paste an existing `upi://pay?...` link to auto-fill). Supports both **Fixed** and **Dynamic** amounts.
- **Social (11 Platforms)** — One unified category for **WhatsApp**, **Instagram**, **Facebook**, **X**, **YouTube**, **Telegram**, **LinkedIn**, **Snapchat**, **Discord**, **GitHub**, and **Reddit**, each with its own minimal official vector icon.
- **Contact (vCard 3.0)** — Save name, phone number, email, and organization so anyone can add your contact in one scan.
- **Location** — Paste a Google Maps link or enter latitude/longitude coordinates.
- **Website / Link** — Automatically adds `https://` when missing.
- **Plain Text** — Store Wi-Fi notes, codes, addresses, or any short text.
- **Image QR (Static)** — Import an existing QR screenshot from your gallery or snap a photo, crop it square with the built-in crop tool, and store it on a crisp white plate (EXIF-aware, saved `≤ 1024 px`).

### Instant Dynamic UPI "Set Amount"
- Leave **Amount** empty when saving a UPI QR to make it **Dynamic**.
- Tap the highlighted amber **`₹ Set amount`** button (`#FFC107` / `#1F1400`, >10:1 contrast in light & dark mode) on the full-screen view to regenerate the QR instantly with quick chips (`₹50` / `₹100` / `₹500` / `₹1000`).
- **Signed merchant QRs** (`sign=`) keep their original payload verbatim and lock amount editing so they stay valid.
- Optionally tap **Save with amount** to lock a temporary amount into the QR.

### Adaptive Home-Screen Widgets
- Built with **Jetpack Glance** — resize to **compact square**, **standard card**, or **wide horizontal banner** layouts automatically.
- Pin multiple independent widgets, each with its own QR and theme.
- **Enter amount straight from the widget**: Dynamic UPI widgets show an amber **`₹ Set amount`** pill that opens a zero-lag floating keypad popup right over your home screen — no full app wait!
- Auto-updates whenever a QR is edited, deleted, or restored, and shows a clean **"QR removed"** state when needed.
- Custom rounded loading & API 31+ picker preview layouts, plus dark-mode-aware widget picker with search.

### Built-in Fast QR Scanner (Zero External Apps)
- 100% self-contained **`camera2` + ZXing core** scanner — no Play Services, ML Kit, or third-party scanner apps required.
- Scans **any** QR code directly from the camera or from a **gallery image** (multi-pass normal + inverted decoding with quiet-zone padding).
- Automatically classifies scanned codes into **UPI**, **Social** (with exact platform), **Location**, **Contact**, **Link**, or **Text** — while preserving original payloads verbatim.
- Smooth viewfinder with tap-to-refocus, torch toggle, animated scan line, haptic feedback, duplicate check, and **`EDIT` / `UNDO`** snackbar.

### Beautiful Customization & Safety
- **6 High-Contrast QR Themes** — `Classic`, `Midnight`, `Ocean`, `Forest`, `Amber`, and `Rose`, verified by a built-in **WCAG contrast guard (≥ 4.5:1)** so every code stays reliably scannable.
- **Custom Icon Inside QR** — Pick **None**, **Preset icons**, **any Emoji** (with a `+ More` custom emoji picker supporting full grapheme clusters), or a **cropped custom image** (`≤ 128 px`). Forces error correction **H** and runs an automatic ZXing self-check (retries at 15% and drops the icon if content is too dense).
- **App Theme** — `System`, `Light`, or `Dark`, with Material You dynamic colors on Android 12+.
- **Unobstructed Card Design** — Clean hairline-bordered cards with nothing overlapping your QR plates, even at large font scales or narrow widths.
- **Smart Phone Field** — Reusable country-code selector with flag emojis and searchable list (~60 countries, no heavy `libphonenumber`).

### Recycle Bin & Reliable Undo
- Swipe left on any card (or tap **Delete** from the menu / full-screen view) to move it to the **Recycle Bin**.
- Tap **`UNDO`** on the confirmation bar to restore it immediately to its exact original spot.
- Choose how long deleted QRs stay in the Recycle Bin: **`15 days`** (default), **`30 days`**, **`6 months`**, or **`1 year`**.
- **Restore selected QRs** (multi-select checkboxes + `Select all`), **Restore 1-tap**, **Delete permanently**, or **Empty bin** anytime. Orphaned image files are cleaned up safely only when no other QR references them.

### Automatic GitHub Updates
- Checks `D3X4/QR-Wallet` GitHub Releases automatically using zero extra dependencies (`HttpURLConnection` + `JobScheduler`).
- Choose how often to check inside **Info → App updates**: **`Daily`** (default), **`Weekly`**, **`Monthly`**, or **`Manual only`**.
- Sends an Android notification when a newer release is published (never nags twice for the same version).
- Shows an in-app **Update** banner + changelog dialog with **live download progress** and direct Android **APK install prompt** (`REQUEST_INSTALL_PACKAGES`).

### Everyday Actions
- **Full-screen display** with automatic maximum screen brightness for fast scanning.
- **One-tap copy** on QR payloads.
- **Share PNG** via `FileProvider` or **Save to gallery** (`MediaStore` on Android 10+).
- **Edit**, **Duplicate**, **Rename** (for Image QRs), and **Add to home screen** shortcut.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & UI | Kotlin, Jetpack Compose, Material 3 (Material You) |
| Widgets | Jetpack Glance (`glance-appwidget`, `glance-material3`) |
| QR Engine & Scanner | ZXing core (`com.google.zxing:core`) + Android `camera2` |
| Updates | GitHub Releases API (`HttpURLConnection` + `JobScheduler` + `FileProvider` installer) |
| Storage | DataStore Preferences + `kotlinx-serialization` JSON |
| Media | `PickVisualMedia`, `TakePicture`, `ExifInterface`, in-house square cropper |
| Architecture | Single-module, single-Activity (`MainActivity` + widget activities), `ViewModel` + `StateFlow` |
| Size & Compatibility | `minSdk 24`, `targetSdk 35`, R8 minify + resource shrinking + English-only locale filter (**~2.4 MB universal APK**) |

No Room, no Hilt, no Retrofit, no Coil, no Navigation library, no Play Services / ML Kit, and no `material-icons-extended`.

## Project Structure

```text
app/src/main/java/io/github/d3x4/qrwallet/
├── MainActivity.kt              # SplashScreen + deep-link launcher
├── data/                        # Models, Countries, ContrastGuard, PayloadBuilder, DataStore repo
├── qr/                          # QrGenerator, ImageStore, QrExporter, QrImageDecoder
├── ui/                          # Home, Form, Detail, Scanner, RecycleBin, Info, IconPicker, PhoneField, Crop
└── widget/                      # Adaptive Glance QrWidget, WidgetConfigActivity, WidgetAmountActivity
design/
├── playstore_icon_512.png       # Launcher icon render (kept out of res/)
├── icon_preview.png             # Mask/size icon preview sheet
└── screenshots/                 # README UI preview images
tools/make_icons.sh              # Optional ImageMagick icon helper
```

## Build & Test

```bash
./gradlew testDebugUnitTest assembleRelease
```

On Termux (`aarch64`), pass the native `aapt2` override:

```bash
gradle --no-daemon -Pandroid.aapt2FromMavenOverride="$PREFIX/bin/aapt2" testDebugUnitTest assembleRelease
```

Unit tests (`testDebugUnitTest`):
- `PayloadBuilderTest` — QR payload builders & validation
- `UpiParserTest` — UPI parsing, `sign=` preservation, and auto-classification
- `ContrastGuardTest` — WCAG ≥ 4.5:1 theme contrast guard
- `TrashRetentionTest` — Recycle Bin expiration windows & remaining-day rounding

## Privacy

- **Offline-first** — your QR codes, notes, contacts, and images never leave your device.
- No analytics, no ads, no accounts, and no cloud sync.
- The only network request is the optional GitHub Releases update check (which you can switch to **Manual only** anytime in **Info → App updates**).
- Camera permission is only requested when you open the built-in scanner or take a photo for an Image QR.

## Author

Built by **[@D3X4](https://github.com/D3X4)**.
