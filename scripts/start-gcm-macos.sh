#!/usr/bin/env bash
# One-shot: free port 5555, start server in a new Terminal tab, then launch the client.
set -euo pipefail
source "$(dirname "$0")/gcm-env.sh"
cd "$GCM_ROOT"

if [[ ! -f "$GCM_ROOT/target/GCM-1.0-SNAPSHOT-server.jar" ]]; then
  echo "Building first..."
  ./scripts/build.sh
fi

export GCM_SKIP_EUROPEAN_SEED=true
PORT="${GCM_SERVER_PORT:-5555}"

pkill -f "GCM-1.0-SNAPSHOT-server.jar" 2>/dev/null || true
sleep 1

# Open server in a new Terminal window (macOS)
osascript <<APPLESCRIPT
tell application "Terminal"
  activate
  do script "cd '$GCM_ROOT' && export GCM_SKIP_EUROPEAN_SEED=true && ./scripts/run-server.sh $PORT"
end tell
APPLESCRIPT

echo "Waiting for server on 127.0.0.1:$PORT ..."
ready=0
for _ in $(seq 1 45); do
  if nc -z 127.0.0.1 "$PORT" 2>/dev/null; then
    ready=1
    break
  fi
  sleep 1
done

if [[ "$ready" -ne 1 ]]; then
  echo "Server did not open port $PORT in time."
  echo "Check the Terminal window titled run-server — MySQL must be running."
  exit 1
fi

echo "Server is up. Starting client..."
exec ./scripts/run-client.sh 127.0.0.1 "$PORT"
