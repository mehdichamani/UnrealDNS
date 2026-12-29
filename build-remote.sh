#!/usr/bin/env bash
# Sync UnrealDNS sources to the phone, build the APK there, and fetch it locally.
# Usage:
#   ./build-remote.sh                 # sync + build + fetch APK into dist/
#   ./build-remote.sh --install       # also install/update the APK on the phone via rish
#   ./build-remote.sh --host HOST     # force one SSH host
# Hosts are tried in order: s24-home, s24-vpn (override with UNREALDNS_HOSTS).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REMOTE_DIR="${UNREALDNS_REMOTE_DIR:-projects/UnrealDNS}"
INSTALL=0
HOST_OVERRIDE="${UNREALDNS_HOST:-}"

usage() {
    sed -n '2,9p' "$0" | sed 's/^# \{0,1\}//'
}

while [ "$#" -gt 0 ]; do
    case "$1" in
        --install) INSTALL=1 ;;
        --host)
            shift
            [ "$#" -gt 0 ] || { echo "--host needs a value" >&2; exit 2; }
            HOST_OVERRIDE="$1"
            ;;
        -h|--help) usage; exit 0 ;;
        *) echo "unknown option: $1" >&2; usage >&2; exit 2 ;;
    esac
    shift
done

if [ -n "$HOST_OVERRIDE" ]; then
    CANDIDATES=("$HOST_OVERRIDE")
else
    read -r -a CANDIDATES <<< "${UNREALDNS_HOSTS:-s24-home s24-vpn}"
fi

HOST=""
for candidate in "${CANDIDATES[@]}"; do
    if ssh -o ConnectTimeout=5 -o BatchMode=yes -o StrictHostKeyChecking=accept-new \
        "$candidate" "true" >/dev/null 2>&1; then
        HOST="$candidate"
        break
    fi
done

if [ -z "$HOST" ]; then
    echo "No reachable phone host. Tried: ${CANDIDATES[*]}" >&2
    echo "Check that the phone is online (s24-home on LAN or s24-vpn over WireGuard)." >&2
    exit 1
fi
echo "==> Using phone host: $HOST"

echo "==> Syncing sources to $HOST:$REMOTE_DIR"
ssh "$HOST" "mkdir -p '$REMOTE_DIR'"
rsync -az --delete \
    --exclude 'build/' \
    --exclude 'dist/' \
    --exclude '.git/' \
    "$ROOT/" "$HOST:$REMOTE_DIR/"

echo "==> Building UnrealDNS on $HOST"
ssh "$HOST" "cd '$REMOTE_DIR' && chmod +x build.sh && ./build.sh"

VERSION="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$ROOT/AndroidManifest.xml" | head -n 1)"
if [ -z "$VERSION" ]; then
    echo "Could not read versionName from AndroidManifest.xml" >&2
    exit 1
fi

mkdir -p "$ROOT/dist"
APK_LOCAL="$ROOT/dist/UnrealDNS-v${VERSION}.apk"
rsync -az "$HOST:$REMOTE_DIR/build/UnrealDNS.apk" "$APK_LOCAL"
cp "$APK_LOCAL" "$ROOT/dist/UnrealDNS-latest.apk"
(cd "$ROOT/dist" && sha256sum "UnrealDNS-v${VERSION}.apk" > SHA256SUMS)
echo "==> APK ready: $APK_LOCAL"
cat "$ROOT/dist/SHA256SUMS"

if [ "$INSTALL" = "1" ]; then
    echo "==> Installing on phone via rish"
    ssh "$HOST" "cd '$REMOTE_DIR' && cp build/UnrealDNS.apk /sdcard/Download/UnrealDNS.apk && rish -c 'cp /sdcard/Download/UnrealDNS.apk /data/local/tmp/UnrealDNS.apk && cmd package install -r --user 0 /data/local/tmp/UnrealDNS.apk'"
fi
