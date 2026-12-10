#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"

file=$(pid_file)
[[ -f $file ]] || exit 0
pid=$(tr -d '[:space:]' < "$file")
[[ $pid =~ ^[0-9]+$ ]] || {
  rm -f "$file" "$(port_file)"
  exit 0
}
[[ $pid -gt 1 ]] || exit 0
if pid_alive "$pid"; then
  kill "$pid" 2>/dev/null || true
  for _ in $(seq 1 25); do
    pid_alive "$pid" || break
    sleep 0.2
  done
  if pid_alive "$pid"; then
    kill -9 "$pid" 2>/dev/null || true
  fi
fi
rm -f "$file" "$(port_file)"
exit 0
