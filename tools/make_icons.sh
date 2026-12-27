#!/usr/bin/env bash
# Reproducible icon asset generator for QR Wallet (requires ImageMagick 7 `magick` or 6 `convert`).
# Place the raw source logo at design/154936.png, then run: ./tools/make_icons.sh
set -euo pipefail

SRC="${1:-design/154936.png}"
BG="#06303B"
RES="app/src/main/res"
OUT_STORE="design/playstore_icon_512.png"

if command -v magick >/dev/null 2>&1; then
  IM="magick"
elif command -v convert >/dev/null 2>&1; then
  IM="convert"
else
  echo "Error: ImageMagick (magick or convert) not found." >&2
  exit 1
fi

if [[ ! -f "$SRC" ]]; then
  echo "Error: source logo not found at $SRC" >&2
  exit 1
fi

TMP="$(mktemp -d "${TMPDIR:-/tmp}/qrwallet_icons.XXXXXX")"
trap 'rm -rf "$TMP"' EXIT

# 1. Remove OUTER near-white background via flood-fill from all 4 corners (preserves enclosed whites)
$IM "$SRC" -alpha set -fuzz 14% \
  -fill none \
  -draw "color 0,0 floodfill" \
  -draw "color $(( $(identify -format '%w' "$SRC") - 1 )),0 floodfill" \
  -draw "color 0,$(( $(identify -format '%h' "$SRC") - 1 )) floodfill" \
  -draw "color $(( $(identify -format '%w' "$SRC") - 1 )),$(( $(identify -format '%h' "$SRC") - 1 )) floodfill" \
  -trim +repage \
  -channel A -morphology Erode Disk:1 +channel \
  "$TMP/trimmed.png"

# 2. Adaptive foreground: 432x432 transparent canvas, glyph scaled to ~50% width (216px)
mkdir -p "$RES/drawable-nodpi"
$IM "$TMP/trimmed.png" -resize 216x216 -gravity center -background none -extent 432x432 \
  "$RES/drawable-nodpi/ic_launcher_foreground.png"

# 3. Monochrome layer (Android 13+ themed icons): cyan area opaque, whites become holes
$IM "$TMP/trimmed.png" -alpha extract "$TMP/outer_mask.png"
$IM "$TMP/trimmed.png" -colorspace HSL -channel S -separate +channel -threshold 25% "$TMP/cyan_mask.png"
$IM "$TMP/cyan_mask.png" "$TMP/outer_mask.png" -compose Multiply -composite \
  -resize 216x216 -gravity center -background black -extent 432x432 \
  -alpha copy -fill black -colorize 100 \
  "$RES/drawable-nodpi/ic_launcher_monochrome.png"

# 4. In-app mark: single transparent trimmed WebP (max 512 px)
$IM "$TMP/trimmed.png" -resize "512x512>" -quality 90 "$RES/drawable-nodpi/logo_mark.webp"

# 5. Play Store 512 px icon (kept outside res/)
$IM -size 512x512 "xc:${BG}" \
  \( "$TMP/trimmed.png" -resize 310x310 \) \
  -gravity center -composite "$OUT_STORE"

# 6. Legacy ic_launcher & ic_launcher_round PNGs (mdpi..xxxhdpi: 48/72/96/144/192)
declare -A DENSITIES=( [mdpi]=48 [hdpi]=72 [xhdpi]=96 [xxhdpi]=144 [xxxhdpi]=192 )
for dpi in "${!DENSITIES[@]}"; do
  sz="${DENSITIES[$dpi]}"
  dir="$RES/mipmap-${dpi}"
  mkdir -p "$dir"
  glyph=$(( sz * 62 / 100 ))

  $IM -size "${sz}x${sz}" "xc:${BG}" \
    \( "$TMP/trimmed.png" -resize "${glyph}x${glyph}" \) \
    -gravity center -composite "$dir/ic_launcher.png"

  $IM -size "${sz}x${sz}" xc:none -fill white \
    -draw "circle $((sz/2)),$((sz/2)) $((sz/2)),0" "$TMP/circle_${sz}.png"
  $IM "$dir/ic_launcher.png" "$TMP/circle_${sz}.png" -alpha off -compose CopyOpacity -composite \
    "$dir/ic_launcher_round.png"
done

echo "Done! Generated adaptive foreground/monochrome, logo_mark.webp, legacy mipmaps, and $OUT_STORE."
echo "Remember to remove duplicate vector drawables and point mipmap-anydpi-v26 <monochrome> to @drawable/ic_launcher_monochrome."
