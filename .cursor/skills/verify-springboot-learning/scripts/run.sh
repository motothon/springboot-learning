#!/usr/bin/env bash
set -eu
SCRIPT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
source "$SCRIPT_DIR/lib/common.sh"
cd "$REPO_ROOT"

suite=all
port_arg=
offline=0
out_arg=
while [[ $# -gt 0 ]]; do
  case "$1" in
    --suite)
      suite=${2:-}
      shift 2
      ;;
    --port)
      port_arg=${2:-}
      shift 2
      ;;
    --offline)
      offline=1
      shift
      ;;
    --out)
      out_arg=${2:-}
      shift 2
      ;;
    *)
      echo "bad arg $1" >&2
      exit 2
      ;;
  esac
done

if [[ -z $suite ]]; then
  echo "bad arg" >&2
  exit 2
fi

if [[ -n $port_arg ]]; then
  refuse_port "$port_arg" || exit $?
fi
export VERIFY_SUITE=$suite

for check in "$SCRIPT_DIR"/checks.d/*.sh; do
  source "$check"
done

selected=()
known_suite=0
for id in "${CHECK_ORDER[@]}"; do
  if [[ ${CHECK_SUITE[$id]} == "$suite" ]]; then
    known_suite=1
  fi
  if [[ $suite == all || ${CHECK_SUITE[$id]} == "$suite" ]]; then
    selected+=("$id")
  fi
done
if [[ $suite != all && $known_suite -ne 1 ]]; then
  echo "unknown suite ${suite}" >&2
  exit 2
fi

sha=$(git rev-parse HEAD)
sha7=$(git rev-parse --short=7 HEAD)
stamp=$(date -u +%Y%m%dT%H%M%S)
if [[ -n $out_arg ]]; then
  OUT=$out_arg
else
  OUT="$REPO_ROOT/verification-artifacts/${stamp}-${sha7}"
fi
mkdir -p "$OUT/http" "$OUT/surefire"
export OUT
export OFFLINE=$offline
if [[ -n $(git status --porcelain) ]]; then
  dirty=true
else
  dirty=false
fi
cat > "$OUT/meta.properties" <<EOF
sha=${sha}
dirty=${dirty}
startedAt=$(date -u +%Y-%m-%dT%H:%M:%SZ)
EOF

launched=0
cleanup_run() {
  if [[ $launched -eq 1 ]]; then
    bash "$SCRIPT_DIR/teardown.sh" || true
    launched=0
  fi
}
trap cleanup_run EXIT

set +e
bash "$SCRIPT_DIR/doctor.sh" > "$OUT/doctor.txt" 2>&1
doc=$?
set -e
if [[ $doc -ne 0 ]]; then
  exit 2
fi

for id in "${selected[@]}"; do
  if [[ ${CHECK_NEED[$id]} == app && $launched -eq 0 ]]; then
    if [[ -n $port_arg ]]; then
      PORT=$port_arg
    else
      PORT=$(pick_free_port) || {
        echo "no free port" >&2
        exit 2
      }
    fi
    export PORT
    bash "$SCRIPT_DIR/launch.sh" --port "$PORT" || exit 2
    launched=1
  fi
  "${CHECK_FN[$id]}"
  if ! grep -q "\"id\":\"${id}\"" "$OUT/checks.ndjson"; then
    record "$id" fail "a result" "no record" "" "check did not record" "" ""
  fi
done

cleanup_run
trap - EXIT

policy=$(policy_file)
code=$(java "$SKILL_ROOT/scripts/Report.java" "$OUT" "$policy") || {
  echo "report failed" >&2
  exit 2
}
code=$(printf '%s' "$code" | tr -d '[:space:]')
exit "$code"
