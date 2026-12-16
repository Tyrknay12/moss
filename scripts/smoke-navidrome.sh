#!/usr/bin/env bash
# Smoke test for the docker-compose Navidrome instance.
set -euo pipefail
BASE_URL="${1:-http://localhost:4533}"
USER="${NAVIDROME_USER:-admin}"
PASS="${NAVIDROME_ADMIN_PASSWORD:-moss-admin}"
SALT="$(openssl rand -hex 8)"
TOKEN="$(printf '%s' "${PASS}${SALT}" | md5sum | cut -d' ' -f1)"
COMMON="u=${USER}&t=${TOKEN}&s=${SALT}&v=1.16.1&c=MossSmoke&f=json"
echo "== ping"
curl -fsS "${BASE_URL}/rest/ping.view?${COMMON}" | python3 -m json.tool
echo "== extensions"
curl -fsS "${BASE_URL}/rest/getOpenSubsonicExtensions.view?${COMMON}" | python3 -m json.tool
echo "== artists"
curl -fsS "${BASE_URL}/rest/getArtists.view?${COMMON}" | python3 -m json.tool | head -40
