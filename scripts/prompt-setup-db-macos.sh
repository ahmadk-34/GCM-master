#!/usr/bin/env bash
# GUI prompt for MySQL root password, then import dump + create gcm_user.
set -euo pipefail
source "$(dirname "$0")/gcm-env.sh"
cd "$GCM_ROOT"

DUMP="${1:-$GCM_ROOT/gcm_full_dump.sql}"
ROOT_PASS=$(osascript <<'APPLESCRIPT'
display dialog "Enter your MySQL root password to import GCM data:" default answer "" with hidden answer buttons {"Cancel", "OK"} default button "OK"
text returned of result
APPLESCRIPT
)

if [[ -z "$ROOT_PASS" ]]; then
  echo "Cancelled."
  exit 1
fi

export PATH="/usr/local/mysql-9.5.0-macos15-arm64/bin:${PATH:-}"
mysql -u root -p"$ROOT_PASS" < "$DUMP"
mysql -u root -p"$ROOT_PASS" <<'SQL'
CREATE DATABASE IF NOT EXISTS gcm CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'gcm_user'@'localhost' IDENTIFIED BY 'StrongPass123!';
GRANT ALL PRIVILEGES ON gcm.* TO 'gcm_user'@'localhost';
FLUSH PRIVILEGES;
SQL

echo "Done. Test:"
mysql -u gcm_user -p'StrongPass123!' -e "SELECT COUNT(*) AS users FROM gcm.users;"
