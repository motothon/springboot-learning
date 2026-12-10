#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"
cd "$REPO_ROOT"

port=""
explicit_port=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --port)
      port=${2:-}
      explicit_port=1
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
if recorded_server_alive; then
  echo "refusing launch; recorded pid $(tr -d '[:space:]' < "$(pid_file)") is still running" >&2
  exit 2
fi
clear_server_record
refuse_port "$port" || exit $?

note_command "./mvnw -B -DskipTests package"
./mvnw -B -DskipTests package
shopt -s nullglob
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
jar_sha=$(git rev-parse HEAD)
if [[ -n $(git status --porcelain) ]]; then
  jar_dirty=true
else
  jar_dirty=false
fi
mkdir -p "$(run_dir)"
printf 'jar=%s\nsha=%s\ndirty=%s\n' "$jar" "$jar_sha" "$jar_dirty" > "$(run_dir)/jar.txt"
if [[ -n ${OUT:-} ]]; then
  printf 'jar=%s\nsha=%s\ndirty=%s\n' "$jar" "$jar_sha" "$jar_dirty" > "$OUT/jar.txt"
fi
note_command "jar sha=${jar_sha} dirty=${jar_dirty}"

mkdir -p "$(run_dir)"
log="${OUT:-$(run_dir)}/app.log"
mkdir -p "$(dirname "$log")"
ready=0
pid=
cleanup_launch() {
  if [[ $ready -ne 1 && -n ${pid:-} ]]; then
    kill "$pid" 2>/dev/null || true
    clear_server_record
  fi
}
trap cleanup_launch EXIT

start_server() {
  note_command "java -jar ${jar} --server.port=${port}"
  ready=0
  java -jar "$jar" --server.port="$port" > "$log" 2>&1 &
  pid=$!
  save_server_identity "$pid"
  printf '%s\n' "$port" > "$(port_file)"
  disown "$pid" 2>/dev/null || true
  local _
  for _ in $(seq 1 30); do
    if ! kill -0 "$pid" 2>/dev/null; then
      return 1
    fi
    local code
    code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 2 "http://127.0.0.1:${port}/" || true)
    if [[ $code == "200" ]]; then
      ready=1
      return 0
    fi
    sleep 1
  done
  return 1
}

if ! start_server; then
  cleanup_launch
  pid=
  ready=0
  if [[ $explicit_port -eq 1 ]]; then
    echo "server was not ready within 30s" >&2
    exit 1
  fi
  port=$(pick_free_port) || {
    echo "no free port" >&2
    exit 2
  }
  refuse_port "$port" || exit $?
  if ! start_server; then
    echo "server was not ready within 30s" >&2
    exit 1
  fi
fi
trap - EXIT
echo "ready port=${port} pid=${pid}"
