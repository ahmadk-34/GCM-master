#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/gcm-env.sh"
cd "$GCM_ROOT"

echo "Building GCM (JavaFX platform: auto-detected by Maven for this OS)..."
mvn clean package -DskipTests "$@"
echo ""
echo "Done. JARs:"
echo "  $GCM_ROOT/target/GCM-1.0-SNAPSHOT-server.jar"
echo "  $GCM_ROOT/target/GCM-1.0-SNAPSHOT-client.jar"
echo "  $GCM_ROOT/target/jfx/"
