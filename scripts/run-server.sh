#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/gcm-env.sh"
cd "$GCM_ROOT"

SERVER_JAR="$GCM_ROOT/target/GCM-1.0-SNAPSHOT-server.jar"
if [[ ! -f "$SERVER_JAR" ]]; then
  echo "Server JAR missing. Run: ./scripts/build.sh"
  exit 1
fi

PORT="${1:-${GCM_SERVER_PORT:-5555}}"
export GCM_SKIP_EUROPEAN_SEED="${GCM_SKIP_EUROPEAN_SEED:-true}"

# Stop a previous server that may be stuck without listening.
if pgrep -f "GCM-1.0-SNAPSHOT-server.jar" >/dev/null 2>&1; then
  echo "Stopping previous GCM server..."
  pkill -f "GCM-1.0-SNAPSHOT-server.jar" 2>/dev/null || true
  sleep 1
fi

echo "Starting GCM server on port $PORT (leave this terminal open)..."
exec java -jar "$SERVER_JAR" "$PORT"
