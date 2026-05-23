#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/gcm-env.sh"
cd "$GCM_ROOT"

CLIENT_JAR="$GCM_ROOT/target/GCM-1.0-SNAPSHOT-client.jar"
JFX_DIR="$GCM_ROOT/target/jfx"
if [[ ! -f "$CLIENT_JAR" ]] || [[ ! -d "$JFX_DIR" ]]; then
  echo "Client JAR or target/jfx missing. Run: ./scripts/build.sh"
  exit 1
fi

HOST="${1:-${GCM_SERVER_HOST:-localhost}}"
PORT="${2:-${GCM_SERVER_PORT:-5555}}"
echo "Starting GCM client → $HOST:$PORT"
exec java --module-path "$JFX_DIR" \
  --add-modules javafx.controls,javafx.fxml \
  -jar "$CLIENT_JAR" "$HOST" "$PORT"
