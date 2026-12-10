COMMON_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
SKILL_ROOT=$(cd "$COMMON_DIR/../.." && pwd)
if [[ -z ${REPO_ROOT:-} ]]; then
  REPO_ROOT=$(git -C "$SKILL_ROOT" rev-parse --show-toplevel)
fi
export SKILL_ROOT REPO_ROOT

if [[ -z ${VERIFY_COMMON_LOADED:-} ]]; then
  VERIFY_COMMON_LOADED=1
  declare -ga CHECK_ORDER=()
  declare -gA CHECK_SUITE=()
  declare -gA CHECK_NEED=()
  declare -gA CHECK_FN=()
  declare -gA CHECK_DESC=()
fi

policy_file() {
  printf '%s' "${VERIFY_POLICY:-$SKILL_ROOT/policy.json}"
}

policy_get() {
  local key=$1
  local line value
  line=$(grep -E "^[[:space:]]*\"${key}\"[[:space:]]*:" "$(policy_file)" | head -n 1)
  [[ -n $line ]] || return 1
  value=$(printf '%s\n' "$line" | sed -E 's/^[^:]*:[[:space:]]*//; s/[[:space:]]*,[[:space:]]*$//; s/[[:space:]]*$//')
  if [[ $value == \"*\" ]]; then
    value=${value#\"}
    value=${value%\"}
    value=${value//\\\"/\"}
    value=${value//\\\\/\\}
  fi
  printf '%s' "$value"
}

policy_array() {
  local key=$1
  local line inner
  line=$(grep -E "^[[:space:]]*\"${key}\"[[:space:]]*:" "$(policy_file)" | head -n 1)
  inner=$(printf '%s\n' "$line" | sed -E 's/^[^[]*\[//; s/\].*$//')
  printf '%s\n' "$inner" | sed -E 's/^[[:space:]]*"//; s/"[[:space:]]*$//; s/"[[:space:]]*,[[:space:]]*"/\n/g'
}

register() {
  local id=$1 suite=$2 need=$3 fn=$4 desc=$5
  CHECK_ORDER+=("$id")
  CHECK_SUITE[$id]=$suite
  CHECK_NEED[$id]=$need
  CHECK_FN[$id]=$fn
  CHECK_DESC[$id]=$desc
}

json_escape() {
  local s=$1
  s=${s//\\/\\\\}
  s=${s//\"/\\\"}
  s=${s//$'\n'/\\n}
  s=${s//$'\r'/\\r}
  s=${s//$'\t'/\\t}
  printf '%s' "$s"
}

note_command() {
  [[ -n ${OUT:-} ]] || return 0
  mkdir -p "$OUT"
  printf '%s\n' "$1" >> "$OUT/commands.txt"
}

record() {
  local id=$1 result=$2 expected=$3 actual=$4 evidence=$5 note=$6 how=$7 number=$8
  mkdir -p "$OUT"
  printf '{"id":"%s","result":"%s","expected":"%s","actual":"%s","evidence":"%s","note":"%s","how":"%s","number":"%s","detail":"%s"}\n' \
    "$(json_escape "$id")" \
    "$(json_escape "$result")" \
    "$(json_escape "$expected")" \
    "$(json_escape "$actual")" \
    "$(json_escape "$evidence")" \
    "$(json_escape "$note")" \
    "$(json_escape "$how")" \
    "$(json_escape "$number")" \
    "$(json_escape "${CHECK_DESC[$id]:-}")" \
    >> "$OUT/checks.ndjson"
}

run_dir() {
  printf '%s/verification-artifacts/.run' "$REPO_ROOT"
}

pid_file() {
  printf '%s/server.pid' "$(run_dir)"
}

port_file() {
  printf '%s/server.port' "$(run_dir)"
}

is_forbidden() {
  case "$1" in
    4813|5613|5614) return 0 ;;
    *) return 1 ;;
  esac
}

port_in_use() {
  local port=$1
  timeout 1 bash -c "echo >/dev/tcp/127.0.0.1/${port}" >/dev/null 2>&1
}

pid_alive() {
  local pid=$1 stat
  [[ $pid =~ ^[0-9]+$ ]] || return 1
  [[ -d /proc/$pid ]] || return 1
  stat=$(ps -p "$pid" -o stat= 2>/dev/null | tr -d '[:space:]' || true)
  [[ -n $stat && $stat != Z* ]]
}

refuse_port() {
  local port=$1
  if [[ ! $port =~ ^[0-9]+$ ]] || is_forbidden "$port" || port_in_use "$port"; then
    echo "refusing port ${port}" >&2
    return 2
  fi
  return 0
}

pick_free_port() {
  local skip=${1:-}
  local port
  for port in $(seq 5671 5699); do
    [[ -n $skip && $port == "$skip" ]] && continue
    is_forbidden "$port" && continue
    if port_in_use "$port"; then
      continue
    fi
    printf '%s' "$port"
    return 0
  done
  return 1
}

expect_status() {
  [[ $1 == "$2" ]]
}

expect_body_eq() {
  local file=$1 expected=$2
  local tmp rc
  tmp=$(mktemp)
  printf '%s' "$expected" > "$tmp"
  cmp -s "$tmp" "$file"
  rc=$?
  rm -f "$tmp"
  return "$rc"
}

expect_html_has() {
  local file=$1
  shift
  local needle
  for needle in "$@"; do
    grep -F -q -- "$needle" "$file" || return 1
  done
}

http_ctype() {
  awk 'tolower($0) ~ /^content-type:/ { sub(/\r/, ""); print; exit }' "$1"
}

http_status_from_headers() {
  awk 'NR==1 {print $2; exit}' "$1" | tr -d '\r'
}

http_get() {
  local path=$1 name=$2
  local dir body headers fixture
  dir="$OUT/http"
  mkdir -p "$dir"
  body="$dir/${name}.body"
  headers="$dir/${name}.headers"
  fixture=${VERIFY_HTTP_FIXTURE:-}
  if [[ -n $fixture && -f $fixture/${name}.body ]]; then
    cp "$fixture/${name}.body" "$body"
    if [[ -f $fixture/${name}.headers ]]; then
      cp "$fixture/${name}.headers" "$headers"
    else
      printf 'HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n' > "$headers"
    fi
    note_command "fixture ${name}"
  else
    note_command "curl http://127.0.0.1:${PORT}${path}"
    curl -sS -D "$headers" -o "$body" -w '%{http_code}' --max-time 10 \
      "http://127.0.0.1:${PORT}${path}" > "$dir/${name}.status" || true
  fi
  if [[ -f $dir/${name}.status ]]; then
    HTTP_STATUS=$(tr -d '[:space:]' < "$dir/${name}.status")
  else
    HTTP_STATUS=$(http_status_from_headers "$headers")
  fi
  HTTP_CTYPE=$(http_ctype "$headers")
  HTTP_BODY_FILE=$body
}

start_holder() {
  local port=$1
  HOLDER_DIR=$(mktemp -d)
  cat > "$HOLDER_DIR/Hold.java" <<'EOF'
public class Hold {
  public static void main(String[] args) throws Exception {
    var socket = new java.net.ServerSocket(Integer.parseInt(args[0]), 50,
        java.net.InetAddress.getByName("127.0.0.1"));
    socket.setSoTimeout(200);
    long end = System.currentTimeMillis() + Long.parseLong(args.length > 1 ? args[1] : "60000");
    System.out.println("HOLDING");
    System.out.flush();
    while (System.currentTimeMillis() < end) {
      try {
        var client = socket.accept();
        client.close();
      } catch (java.net.SocketTimeoutException ignored) {
        continue;
      }
    }
    socket.close();
  }
}
EOF
  java "$HOLDER_DIR/Hold.java" "$port" 60000 > "$HOLDER_DIR/hold.out" 2>&1 &
  HOLDER_PID=$!
  local _
  for _ in $(seq 1 100); do
    if [[ -f $HOLDER_DIR/hold.out ]] && grep -q HOLDING "$HOLDER_DIR/hold.out" && port_in_use "$port"; then
      return 0
    fi
    sleep 0.1
  done
  return 1
}

stop_holder() {
  if [[ -n ${HOLDER_PID:-} ]] && kill -0 "$HOLDER_PID" 2>/dev/null; then
    kill "$HOLDER_PID" 2>/dev/null || true
    wait "$HOLDER_PID" 2>/dev/null || true
  fi
  HOLDER_PID=
  if [[ -n ${HOLDER_DIR:-} ]]; then
    rm -rf "$HOLDER_DIR"
  fi
  HOLDER_DIR=
}

agents_file() {
  if [[ -n ${VERIFY_AGENTS_FILE:-} ]]; then
    printf '%s' "$VERIFY_AGENTS_FILE"
  else
    printf '%s/AGENTS.md' "$REPO_ROOT"
  fi
}

gitignore_file() {
  if [[ -n ${VERIFY_GITIGNORE_FILE:-} ]]; then
    printf '%s' "$VERIFY_GITIGNORE_FILE"
  else
    printf '%s/.gitignore' "$REPO_ROOT"
  fi
}

secret_repo() {
  printf '%s' "${VERIFY_SECRET_REPO:-$REPO_ROOT}"
}
