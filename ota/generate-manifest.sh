#!/usr/bin/env bash
set -euo pipefail

# Generates a verified OTA update-manifest.json from a signed release APK.
# Usage:
#   ./ota/generate-manifest.sh \
#     --apk app/build/outputs/apk/release/app-release.apk \
#     --version-name "1.1.0" \
#     --version-code 2 \
#     --download-url "https://github.com/OWNER/REPO/releases/download/v1.1.0/audio-os-v1.1.0.apk" \
#     --notes-file RELEASE_NOTES.md \
#     --min-supported "1.0" \
#     --mandatory false \
#     --rollout 100 \
#     --out update-manifest.json

APK_PATH=""
VERSION_NAME=""
VERSION_CODE=""
DOWNLOAD_URL=""
NOTES_TEXT="Bug fixes and performance improvements."
NOTES_FILE=""
MIN_SUPPORTED="1.0"
MANDATORY="false"
ROLLOUT="100"
OUT_PATH="update-manifest.json"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --apk) APK_PATH="$2"; shift 2 ;;
    --version-name) VERSION_NAME="$2"; shift 2 ;;
    --version-code) VERSION_CODE="$2"; shift 2 ;;
    --download-url) DOWNLOAD_URL="$2"; shift 2 ;;
    --notes) NOTES_TEXT="$2"; shift 2 ;;
    --notes-file) NOTES_FILE="$2"; shift 2 ;;
    --min-supported) MIN_SUPPORTED="$2"; shift 2 ;;
    --mandatory) MANDATORY="$2"; shift 2 ;;
    --rollout) ROLLOUT="$2"; shift 2 ;;
    --out) OUT_PATH="$2"; shift 2 ;;
    *) echo "Unknown argument: $1" >&2; exit 1 ;;
  esac
done

if [[ ! -f "$APK_PATH" ]]; then
  echo "ERROR: APK file not found at $APK_PATH" >&2
  exit 1
fi

if [[ "$DOWNLOAD_URL" != https://* ]]; then
  echo "ERROR: apkDownloadUrl must start with https://" >&2
  exit 1
fi

if [[ -n "$NOTES_FILE" && -f "$NOTES_FILE" ]]; then
  NOTES_TEXT="$(cat "$NOTES_FILE")"
fi

if command -v sha256sum >/dev/null 2>&1; then
  APK_SHA256="$(sha256sum "$APK_PATH" | awk '{print $1}')"
else
  APK_SHA256="$(shasum -a 256 "$APK_PATH" | awk '{print $1}')"
fi

FILE_SIZE="$(wc -c < "$APK_PATH" | tr -d ' ')"
RELEASE_DATE="$(date -u +%Y-%m-%d)"

python3 - "$OUT_PATH" "$VERSION_NAME" "$VERSION_CODE" "$DOWNLOAD_URL" "$APK_SHA256" "$FILE_SIZE" "$NOTES_TEXT" "$RELEASE_DATE" "$MIN_SUPPORTED" "$MANDATORY" "$ROLLOUT" <<'PYEOF'
import json
import sys

out_path, v_name, v_code, dl_url, sha256, fsize, notes, rdate, min_ver, mandatory, rollout = sys.argv[1:]
manifest = {
    "versionName": v_name,
    "versionCode": int(v_code),
    "apkDownloadUrl": dl_url,
    "apkSha256": sha256.lower(),
    "fileSize": int(fsize),
    "releaseNotes": notes.strip(),
    "releaseDate": rdate,
    "minimumSupportedVersion": min_ver,
    "mandatoryUpdate": mandatory.lower() == "true",
    "rolloutPercentage": max(0, min(100, int(rollout))),
}
with open(out_path, "w", encoding="utf-8") as fh:
    json.dump(manifest, fh, indent=2)
    fh.write("\n")
print(f"Wrote manifest to {out_path} (sha256={sha256}, bytes={fsize})")
PYEOF
