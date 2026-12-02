#!/usr/bin/env bash
set -euo pipefail

# Generates a verified OTA update-manifest.json (and optional GitHub Pages index.html)
# from a signed release APK.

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
HTML_OUT_PATH=""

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
    --html-out) HTML_OUT_PATH="$2"; shift 2 ;;
    *) echo "Unknown argument: $1" >&2; exit 1 ;;
  esac
done

if [[ ! -f "$APK_PATH" || ! -s "$APK_PATH" ]]; then
  echo "ERROR: Non-empty APK file not found at '$APK_PATH'" >&2
  exit 1
fi

if [[ -z "${VERSION_NAME// }" ]]; then
  echo "ERROR: --version-name is required and cannot be empty" >&2
  exit 1
fi

if ! [[ "$VERSION_CODE" =~ ^[0-9]+$ ]] || [[ "$VERSION_CODE" -lt 1 ]]; then
  echo "ERROR: --version-code must be a positive integer (got '$VERSION_CODE')" >&2
  exit 1
fi

if [[ "$DOWNLOAD_URL" != https://* ]]; then
  echo "ERROR: apkDownloadUrl must start with https:// (got '$DOWNLOAD_URL')" >&2
  exit 1
fi

if ! [[ "$ROLLOUT" =~ ^[0-9]+$ ]] || [[ "$ROLLOUT" -lt 0 || "$ROLLOUT" -gt 100 ]]; then
  echo "ERROR: --rollout must be an integer between 0 and 100 (got '$ROLLOUT')" >&2
  exit 1
fi

if [[ -n "$NOTES_FILE" ]]; then
  if [[ ! -f "$NOTES_FILE" ]]; then
    echo "ERROR: --notes-file '$NOTES_FILE' not found" >&2
    exit 1
  fi
  NOTES_TEXT="$(cat "$NOTES_FILE")"
fi

if command -v sha256sum >/dev/null 2>&1; then
  APK_SHA256="$(sha256sum "$APK_PATH" | awk '{print $1}')"
else
  APK_SHA256="$(shasum -a 256 "$APK_PATH" | awk '{print $1}')"
fi

if ! [[ "$APK_SHA256" =~ ^[A-Fa-f0-9]{64}$ ]]; then
  echo "ERROR: Computed invalid SHA-256 '$APK_SHA256'" >&2
  exit 1
fi

FILE_SIZE="$(wc -c < "$APK_PATH" | tr -d ' ')"
RELEASE_DATE="$(date -u +%Y-%m-%d)"
mkdir -p "$(dirname "$OUT_PATH")"

python3 - "$OUT_PATH" "$HTML_OUT_PATH" "$VERSION_NAME" "$VERSION_CODE" "$DOWNLOAD_URL" "$APK_SHA256" "$FILE_SIZE" "$NOTES_TEXT" "$RELEASE_DATE" "$MIN_SUPPORTED" "$MANDATORY" "$ROLLOUT" <<'PYEOF'
import html
import json
import os
import sys

out_path, html_out_path, v_name, v_code, dl_url, sha256, fsize, notes, rdate, min_ver, mandatory, rollout = sys.argv[1:]
manifest = {
    "versionName": v_name.strip(),
    "versionCode": int(v_code),
    "apkDownloadUrl": dl_url.strip(),
    "apkSha256": sha256.lower(),
    "fileSize": int(fsize),
    "releaseNotes": notes.strip() or "Performance improvements and bug fixes.",
    "releaseDate": rdate,
    "minimumSupportedVersion": min_ver.strip() or "1.0",
    "mandatoryUpdate": mandatory.lower() == "true",
    "rolloutPercentage": max(0, min(100, int(rollout))),
}
with open(out_path, "w", encoding="utf-8") as fh:
    json.dump(manifest, fh, indent=2)
    fh.write("\n")

if html_out_path:
    os.makedirs(os.path.dirname(html_out_path) or ".", exist_ok=True)
    size_mb = f"{manifest['fileSize'] / (1024 * 1024):.1f} MB"
    page = f"""<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>AUDIO OS — OTA Release v{html.escape(manifest['versionName'])}</title>
  <style>
    body {{ margin: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif; background: #0c0d10; color: #f3f4f6; display: grid; place-items: center; min-height: 100vh; padding: 24px; }}
    .card {{ max-width: 620px; width: 100%; background: rgba(255,255,255,0.06); border: 1px solid rgba(255,255,255,0.14); border-radius: 24px; padding: 28px; box-sizing: border-box; }}
    .badge {{ display: inline-block; padding: 4px 10px; border-radius: 999px; background: rgba(255,255,255,0.12); font-size: 12px; letter-spacing: 0.06em; text-transform: uppercase; }}
    h1 {{ margin: 12px 0 4px; font-size: 26px; }}
    .meta {{ color: #a1a1aa; font-size: 14px; margin-bottom: 18px; }}
    pre {{ background: rgba(0,0,0,0.35); border: 1px solid rgba(255,255,255,0.08); border-radius: 14px; padding: 14px; white-space: pre-wrap; font-family: ui-monospace, monospace; font-size: 13px; line-height: 1.5; }}
    .btn {{ display: inline-block; margin-top: 14px; margin-right: 10px; padding: 11px 18px; border-radius: 999px; background: #ffffff; color: #0c0d10; font-weight: 600; text-decoration: none; font-size: 14px; }}
    .btn.secondary {{ background: transparent; color: #f3f4f6; border: 1px solid rgba(255,255,255,0.22); }}
    code {{ word-break: break-all; font-size: 12px; color: #d4d4d8; }}
  </style>
</head>
<body>
  <main class="card">
    <span class="badge">AUDIO OS OTA Channel</span>
    <h1>AUDIO OS v{html.escape(manifest['versionName'])} ({manifest['versionCode']})</h1>
    <div class="meta">Released {html.escape(manifest['releaseDate'])} · {size_mb} · Rollout {manifest['rolloutPercentage']}%</div>
    <pre>{html.escape(manifest['releaseNotes'])}</pre>
    <p><strong>APK SHA-256:</strong><br/><code>{html.escape(manifest['apkSha256'])}</code></p>
    <a class="btn" href="{html.escape(manifest['apkDownloadUrl'])}">Download Signed APK</a>
    <a class="btn secondary" href="./update-manifest.json">View update-manifest.json</a>
  </main>
</body>
</html>
"""
    with open(html_out_path, "w", encoding="utf-8") as fh:
        fh.write(page)

print(f"Wrote manifest to {out_path} (sha256={sha256}, bytes={fsize})")
PYEOF
