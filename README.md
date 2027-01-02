<p align="center">
  <img src="design/playstore_icon_512.png" alt="QR Wallet Icon" width="112" />
</p>

<h1 align="center">QR Wallet</h1>

<p align="center">
  A fast, lightweight, 100% offline Android app to create, customize, scan, organize, and display all your QR codes — complete with adaptive home-screen widgets, customizable UPI quick amounts, and a built-in Recycle Bin.
</p>

<p align="center">
  <img alt="Version" src="https://img.shields.io/badge/version-1.3.1-000000" />
  <img alt="Android" src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-3DDC84" />
  <img alt="APK Size" src="https://img.shields.io/badge/universal%20APK-~2.5%20MB-FFC107" />
  <img alt="Offline First" src="https://img.shields.io/badge/privacy-100%25%20offline-000000" />
</p>

---

## Why QR Wallet?

Most QR apps are cluttered with ads, trackers, or require an internet connection just to pull up a payment code. **QR Wallet** keeps every QR code privately on your phone, opens in a split second, stays scannable at maximum brightness, and fits in a tiny **~2.5 MB** universal APK.

## Screenshots

Live captures from **QR Wallet v1.2.2** on Android 14 (1080×2246):

| Home Grid | Dynamic UPI (Full Screen) | Set Amount Sheet | Create & Customize |
| :---: | :---: | :---: | :---: |
| <img src="design/screenshots/home.png" alt="Home Grid" width="210" /> | <img src="design/screenshots/detail_dynamic_upi.png" alt="Dynamic UPI Full Screen" width="210" /> | <img src="design/screenshots/set_amount_sheet.png" alt="Dynamic UPI Set Amount Sheet" width="210" /> | <img src="design/screenshots/create_edit.png" alt="Create and Customize QR" width="210" /> |

| Home-Screen Widget + Reset | Widget Amount Popup | Settings & Info |
| :---: | :---: | :---: |
| <img src="design/screenshots/widget_home.png" alt="Home-Screen Widget with Reset Button" width="210" /> | <img src="design/screenshots/widget_amount_popup.png" alt="Widget Floating Amount Popup" width="210" /> | <img src="design/screenshots/info_screen.png" alt="Settings and Info Screen" width="210" /> |

## Features

### Create QR Codes for Everything (10 Types)
Pick what your QR is **For** and enter only the essentials:
- **UPI Payments** — Enter a UPI ID, payee name, optional amount, and note (or paste an existing `upi://pay?...` link to auto-fill). Supports both **Fixed** and **Dynamic** amounts, with the official monochrome UPI wordmark and dual-chevron filter chip icon.
- **Social (11 Platforms)** — One unified category for **WhatsApp**, **Instagram**, **Facebook**, **X**, **YouTube**, **Telegram**, **LinkedIn**, **Snapchat**, **Discord**, **GitHub**, and **Reddit**, each with its own minimal official vector icon.
- **Wi-Fi** — Store SSID, password, encryption (`WPA` / `SAE` / `WEP` / `nopass`), and hidden-network toggle for instant share & connect.
- **Contact (vCard 3.0)** — Save name, phone number, email, and organization so anyone can add your contact in one scan.
- **Email** — Build `mailto:` QR codes with recipient, subject, and body.
- **Phone** — Store one-tap `tel:` numbers with country-code picker.
- **Location** — Paste a Google Maps link or enter latitude/longitude coordinates.
- **Website / Link** — Automatically adds `https://` when missing and detects social links with a one-tap switch chip.
- **Plain Text** — Store notes, codes, addresses, or any short text.
- **Image QR (Static)** — Import an existing QR screenshot from your gallery or snap a photo, crop it square with the built-in crop tool, and store it on a crisp white plate (EXIF-aware, saved `≤ 1024 px`).

### Instant Dynamic UPI & Customizable Quick Amounts
- Leave **Amount** empty when saving a UPI QR to make it **Dynamic**.
- Tap the highlighted amber **`₹ Set amount`** button (`#FFC107` / `#1F1400`, >10:1 contrast in light & dark mode) on the full-screen view to regenerate the QR instantly with live preview.
- **Customizable Quick Amounts** — Customize 1–4 preset chips (default `₹50`, `₹100`, `₹500`, `₹1000`) with validation, duplicate detection, and one-tap **Reset defaults**. Changes sync instantly across the in-app **Set amount** sheet, the **home-screen widget popup**, and **Info → Quick amounts**.
- **Signed merchant QRs** (`sign=`) keep their original payload verbatim and lock amount editing so they stay valid.
- Optionally tap **Save with amount** to lock a temporary amount into the QR.

### Adaptive Home-Screen Widgets (QR Code + QR Scanner)
- **QR Code Widget** (default **`3×3` / `180×180 dp`**, resizable down to `110 dp`):
  - Built with **Jetpack Glance** — clean full-bleed concentric rounded card (`24 dp` outer / `14 dp` QR plate) with button width matched precisely to the QR width.
  - **Multi-QR switching**: Pick up to 3 QRs per widget using the highlighted **`Multi`** button in the widget picker and switch seamlessly with `‹ ›` controls.
  - **Zero-lag Floating Amount Popup**: Wider centered dialog (`94%` width) with left official monochrome UPI pill, payee name & UPI ID on the right, centered hero `₹` input, customizable quick amounts, single-row segmented **Auto-reset timer** (**`3M` default**, `Off` / `1m` / `3m` / `5m` / `Custom`), and scrollable **`Cancel`/`Clear`** + **`Full screen`** actions.
  - **Circular Decreasing Countdown Ring**: Shows a crisp transparent amber ring sweeping clockwise with a minimal centered digit (`3M`, `2M`, `1M`, `45s`, `9s`) beside the amount pill, updating every 15 s (5 s in the final minute) and auto-clearing at `0s`.
  - **Smart Re-tap Clear**: Tapping an already-set amount pill clears the previous amount automatically and opens the popup ready for a fresh entry.
  - **One-tap Reset (Clear Amount)** button beside the active amount pill, plus **`Set ₹ Amount`** (clean text, single UPI logo beside the QR name).
  - Auto-updates whenever a QR is edited, deleted, or restored, and shows a clean **"QR removed"** state when needed.
- **QR Scanner Widget** (`1×1` icon tile, `2×1` wide pill, or larger resizable square):
  - Pitch-black + amber instant shortcut widget that launches the built-in QR scanner directly from your home screen.

### Built-in Fast QR Scanner (Zero External Apps)
- 100% self-contained **`camera2` + ZXing core** scanner — no Play Services, ML Kit, or third-party scanner apps required.
- Accessible directly via the dedicated **QR Scanner floating button** above **New QR** on the Home screen or the **QR Scanner home-screen widget**.
- Scans **any** QR code directly from the camera or from a **gallery image** (multi-pass normal + inverted decoding with quiet-zone padding).
- Interactive **Scan Result Sheet** with smart actions (open UPI, connect Wi-Fi, dial phone, compose email, open link, save to wallet), optional **Scan History** (up to 50 entries), duplicate detection, and **`EDIT` / `UNDO`** snackbar.
- Smooth viewfinder with tap-to-refocus, torch toggle, animated scan line, and haptic feedback.

### Beautiful Customization, Backup & Safety
- **Minimalist Black-and-White Logo** — Crisp white wallet-QR mark on a pitch-black `#000000` background (pure VectorDrawables + 4×-supersampled legacy launcher PNGs + themed Android 13+ monochrome icon).
- **QR Styling Engine** — 6 high-contrast themes (`Classic`, `Midnight`, `Ocean`, `Forest`, `Amber`, `Rose`), custom **FG / BG / Eye colors**, **pattern styles** (`Square`, `Rounded`, `Dots`), **eye styles** (`Square`, `Rounded`, `Circle`), **icon sizes**, **error correction override**, and **export frames**, guarded by a **WCAG contrast guard (≥ 4.5:1)**.
- **Original Full-Color UPI App Icons Inside QR** — Pick **None**, **Preset icons** (including **GPay**, **PhonePe**, **Paytm**, **BHIM**, **CRED**, **Navi**, **Amazon Pay**, and **MobiKwik** rendered in their original brand colors, plus 11 social & utility icons), **any Emoji** (`+ More` custom grapheme picker), or a **cropped custom image** (`≤ 128 px`). Runs automatic ZXing self-check to keep codes scannable.
- **Encrypted Wallet Backup & Restore** — Export and import password-protected backups (`BackupCrypto`) safely offline.
- **Favorites** — Star your most-used QR codes and filter them with the **Favorites** chip on Home.
- **App Theme** — `System`, `Light`, or `Dark`, with Material You dynamic colors on Android 12+.
- **Unobstructed Card Design** — Clean hairline-bordered cards with nothing overlapping your QR plates, even at large font scales or narrow widths.
- **Smart Phone Field** — Reusable country-code selector with flag emojis and searchable list (~60 countries, no heavy `libphonenumber`).

### Recycle Bin & Reliable Undo
- Swipe left on any card (or tap **Delete** from the menu / full-screen view) to move it to the **Recycle Bin**.
- Tap **`UNDO`** on the Material 3 snackbar to restore it immediately to its exact original spot — uses non-saveable `SwipeToDismissBoxState` so restored cards never immediately re-delete.
- **Gallery-style Recycle Bin grid** — Displays deleted QRs in an adaptive 2-column grid with a clear **`xx days`** countdown pill directly below each QR (highlighted when ≤ 3 days remain).
- **Minimal Timeline Auto-Delete Picker** — Tap **Auto-delete after** to pick **`15 days`** (default), **`30 days`**, **`6 months`**, or **`1 year`** from a compact bottom sheet with an animated stepped timeline track (legacy `Forever` preferences migrate cleanly to `1 year`).
- **Restore selected QRs** (multi-select tap/long-press + `Select all`), **Restore 1-tap**, **Delete permanently**, or **Empty bin** anytime. Orphaned image files are cleaned up safely only when no other QR references them.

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
- **Search & Filter** by name, label, or QR type chip on the Home screen.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language & UI | Kotlin, Jetpack Compose, Material 3 (Material You) |
| Widgets | Jetpack Glance (`glance-appwidget`, `glance-material3`, `ActionCallback`) |
| QR Engine & Scanner | ZXing core (`com.google.zxing:core`) + Android `camera2` |
| Updates | GitHub Releases API (`HttpURLConnection` + `JobScheduler` + `FileProvider` installer) |
| Storage | DataStore Preferences + `kotlinx-serialization` JSON |
| Media | `PickVisualMedia`, `TakePicture`, `ExifInterface`, in-house square cropper |
| Architecture | Single-module, single-Activity (`MainActivity` + widget activities), `ViewModel` + `StateFlow` |
| Size & Compatibility | `minSdk 24`, `targetSdk 35`, R8 minify + resource shrinking + English-only locale filter (**~2.5 MB universal APK**) |

No Room, no Hilt, no Retrofit, no Coil, no Navigation library, no Play Services / ML Kit, and no `material-icons-extended`.

## Project Structure

```text
app/src/main/java/io/github/d3x4/qrwallet/
├── MainActivity.kt              # SplashScreen + deep-link launcher
├── data/                        # Models, Countries, ContrastGuard, PayloadBuilder, WifiHelper, BackupCrypto, DataStore repo
├── qr/                          # QrGenerator, ImageStore, QrExporter, QrImageDecoder
├── ui/                          # Home, Form, Detail, Scanner, ScanResultSheet, RecycleBin, Info, QuickAmountsDialog, IconPicker, PhoneField, Crop
├── update/                      # UpdateChecker, UpdateJobService, ApkDownloader, AppVersion
└── widget/                      # Adaptive QrWidget, QrScannerWidget, WidgetResetAlarm, WidgetConfigActivity, WidgetAmountActivity
app/src/main/res/drawable/       # Minimal & full-color vector drawables (UPI wordmark/arrows, 8 UPI apps, 11 social, pitch-black logo)
design/
├── playstore_icon_512.png       # Launcher icon render (kept out of res/)
├── icon_preview.png             # Mask/size icon preview sheet
└── screenshots/                 # Live device captures for README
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
- `TrashRetentionTest` — 15-day default, 1-year retention, expiration windows & remaining-day rounding
- `QuickAmountsTest` — quick-amount defaults, sanitization, deduplication & 4-item cap
- `AppVersionTest` — release tag normalization & semver comparison
- `WidgetCountdownTest` — minimal countdown labels (`12M`, `3M`, `45s`, `9s`)
- `WifiAndTimeoutTest` — Wi-Fi QR parsing/escaping & reset timer formatting/clamping

## Privacy

- **Offline-first** — your QR codes, notes, contacts, and images never leave your device.
- No analytics, no ads, no accounts, and no cloud sync.
- The only network request is the optional GitHub Releases update check (which you can switch to **Manual only** anytime in **Info → App updates**).
- Camera permission is only requested when you open the built-in scanner or take a photo for an Image QR.

## Author

Built by **[@D3X4](https://github.com/D3X4)**.
