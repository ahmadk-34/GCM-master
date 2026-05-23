#!/usr/bin/env bash
# One-time / repeat: create gcm DB user and import dump (macOS / Linux).
set -euo pipefail
source "$(dirname "$0")/gcm-env.sh"
cd "$GCM_ROOT"

DUMP="${1:-$GCM_ROOT/gcm_full_dump.sql}"
if [[ ! -f "$DUMP" ]]; then
  echo "Dump not found: $DUMP"
  echo "Place gcm_full_dump.sql in the project root or pass its path as the first argument."
  exit 1
fi

if ! command -v mysql >/dev/null 2>&1; then
  echo "mysql CLI not found. Install MySQL 8+ or add its bin directory to PATH."
  exit 1
fi

echo "This script needs MySQL running and your MySQL root password."
echo "Dump file: $DUMP"
echo ""

read -r -p "MySQL root user [root]: " ROOT_USER
ROOT_USER="${ROOT_USER:-root}"
read -r -s -p "MySQL root password: " ROOT_PASS
echo ""

mysql -u "$ROOT_USER" -p"$ROOT_PASS" < "$DUMP"

mysql -u "$ROOT_USER" -p"$ROOT_PASS" <<'SQL'
CREATE DATABASE IF NOT EXISTS gcm CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'gcm_user'@'localhost' IDENTIFIED BY 'StrongPass123!';
GRANT ALL PRIVILEGES ON gcm.* TO 'gcm_user'@'localhost';
FLUSH PRIVILEGES;
SQL

echo ""
echo "Database ready. Before first server start (if dump already had cities):"
echo "  export GCM_SKIP_EUROPEAN_SEED=true"
