#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"

file=$(pid_file)
[[ -f $file ]] || exit 0
pid=$(tr -d '[:space:]' < "$file")
if [[ ! $pid =~ ^[0-9]+$ ]] || [[ $pid -le 1 ]]; then
  clear_server_record
  exit 0
fi
if ! pid_alive "$pid"; then
  clear_server_record
  exit 0
fi
if ! server_identity_matches "$pid"; then
  mkdir -p "$(run_dir)"
  printf '%s pid=%s reason=identity-mismatch\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$pid" \
    >> "$(run_dir)/teardown-refused.log"
  echo "teardown refused pid ${pid}; identity does not match" >&2
  exit 0
fi
kill "$pid" 2>/dev/null || true
for _ in $(seq 1 25); do
  pid_alive "$pid" || break
  sleep 0.2
done
if pid_alive "$pid"; then
  kill -9 "$pid" 2>/dev/null || true
fi
clear_server_record
exit 0
