#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"
cd "$REPO_ROOT"

port=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --port)
      port=${2:-}
      shift 2
      ;;
    *)
      echo "bad arg $1" >&2
      exit 2
      ;;
  esac
done

if [[ -z $port ]]; then
  port=$(pick_free_port) || {
    echo "no free port" >&2
    exit 2
  }
fi
refuse_port "$port" || exit $?

shopt -s nullglob
jars=(target/*.jar)
if [[ ${#jars[@]} -eq 0 ]]; then
  note_command "./mvnw -B -DskipTests package"
  ./mvnw -B -DskipTests package
fi

mapfile -t jars < <(find target -maxdepth 1 -type f -name '*.jar' \
  ! -name '*.original' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | sort)
if [[ ${#jars[@]} -eq 0 ]]; then
  echo "no jar" >&2
  exit 1
fi
jar=${jars[0]}
if [[ ${#jars[@]} -gt 1 ]]; then
  jar=$(ls -S "${jars[@]}" | head -n 1)
fi

mkdir -p "$(run_dir)"
log="${OUT:-$(run_dir)}/app.log"
mkdir -p "$(dirname "$log")"
note_command "java -jar ${jar} --server.port=${port}"
ready=0
pid=
cleanup_launch() {
  if [[ $ready -ne 1 && -n $pid ]]; then
    kill "$pid" 2>/dev/null || true
    rm -f "$(pid_file)" "$(port_file)"
  fi
}
trap cleanup_launch EXIT
java -jar "$jar" --server.port="$port" > "$log" 2>&1 &
pid=$!
printf '%s\n' "$pid" > "$(pid_file)"
printf '%s\n' "$port" > "$(port_file)"
disown "$pid" 2>/dev/null || true

for _ in $(seq 1 30); do
  if ! kill -0 "$pid" 2>/dev/null; then
    echo "server exited before ready" >&2
    exit 1
  fi
  code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 2 "http://127.0.0.1:${port}/" || true)
  if [[ $code == "200" ]]; then
    ready=1
    break
  fi
  sleep 1
done

if [[ $ready -ne 1 ]]; then
  echo "server was not ready within 30s" >&2
  exit 1
fi
trap - EXIT
echo "ready port=${port} pid=${pid}"
