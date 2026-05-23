#!/usr/bin/env bash
# Shared paths for GCM on macOS / Linux. Source from other scripts:  source "$(dirname "$0")/gcm-env.sh"

GCM_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export GCM_ROOT

# Prefer JDK 21+ (project targets release 21). Override: export JAVA_HOME=...
if [[ -z "${JAVA_HOME:-}" ]]; then
  if command -v /usr/libexec/java_home >/dev/null 2>&1; then
    for v in 21 22 23 24 25; do
      if jh="$(/usr/libexec/java_home -v "$v" 2>/dev/null)"; then
        export JAVA_HOME="$jh"
        break
      fi
    done
  fi
fi

# MySQL CLI (Homebrew, Oracle installer, or PATH)
if ! command -v mysql >/dev/null 2>&1; then
  for d in \
    /opt/homebrew/opt/mysql/bin \
    /opt/homebrew/opt/mysql@8.0/bin \
    /usr/local/mysql/bin \
    /usr/local/mysql-*/bin; do
    if [[ -x "$d/mysql" ]]; then
      export PATH="$d:$PATH"
      break
    fi
  done
fi

export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$PATH"
