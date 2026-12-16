#!/usr/bin/env bash
# Builds the JSON feed consumed by Moss → Settings → Updates.
# Usage: scripts/make-update-feed.sh <apk> <versionCode> <versionName> <apkUrl> [notes]
set -euo pipefail
APK="${1:?usage: $0 <apk> <versionCode> <versionName> <apkUrl> [notes]}"
CODE="${2:?versionCode}"
NAME="${3:?versionName}"
URL="${4:?apkUrl}"
NOTES="${5:-}"
SHA="$(sha256sum "$APK" | cut -d' ' -f1)"
python3 - "$CODE" "$NAME" "$URL" "$SHA" "$NOTES" <<'PY'
import json, sys
code, name, url, sha, notes = sys.argv[1:6]
print(json.dumps({
    "versionCode": int(code),
    "versionName": name,
    "apkUrl": url,
    "sha256": sha,
    "notes": notes,
}, ensure_ascii=False, indent=2))
PY
