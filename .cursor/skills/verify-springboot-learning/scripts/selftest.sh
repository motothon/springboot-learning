#!/usr/bin/env bash
set -euo pipefail
SKILL=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
source "$SKILL/scripts/lib/common.sh"
cd "$REPO_ROOT"

fail() {
  echo "selftest fail: $*" >&2
  exit 1
}
ok() {
  echo "selftest ok: $*"
}
result_of() {
  awk -F '\t' -v id="$2" '$1 == id { print $2 }' "$1/checks.tsv"
}
assert_our_server_stopped() {
  local pid=""
  if [[ -f $(pid_file) ]]; then
    pid=$(tr -d '[:space:]' < "$(pid_file)")
  fi
  if [[ -n $pid ]] && server_identity_matches "$pid"; then
    fail "recorded server pid ${pid} is still running"
  fi
}

work=$(mktemp -d)
decoy=
other_pid=
extra_pids=()
trap 'stop_holder || true; if [[ -n ${decoy:-} ]]; then kill "$decoy" 2>/dev/null || true; fi; for p in "${extra_pids[@]+"${extra_pids[@]}"}"; do kill "$p" 2>/dev/null || true; done; bash "$SKILL/scripts/teardown.sh" || true; if [[ -n ${other_pid:-} ]]; then kill "$other_pid" 2>/dev/null || true; fi; rm -rf "$work"' EXIT
if [[ ! -f target/springboot-learning-0.0.1-SNAPSHOT.jar ]]; then
  ./mvnw -B -DskipTests package
fi
other_dir="$work/other-app"
mkdir -p "$other_dir"
cp target/springboot-learning-0.0.1-SNAPSHOT.jar "$other_dir/"
other_port=$(pick_free_port)
(
  cd "$other_dir"
  exec java -jar springboot-learning-0.0.1-SNAPSHOT.jar --server.port="$other_port"
) > "$work/other-app.log" 2>&1 &
other_pid=$!
for _ in $(seq 1 40); do
  if port_in_use "$other_port"; then
    break
  fi
  pid_alive "$other_pid" || fail "other jar exited before listening"
  sleep 0.5
done
port_in_use "$other_port" || fail "other jar did not listen"
before=$(git status --porcelain)
bash "$SKILL/scripts/cleanup.sh"

echo "selftest a: wrong hello expectation"
policy_a="$work/policy-a.json"
cp "$SKILL/policy.json" "$policy_a"
sed -i 's/Hello, Spring Boot!/Hello, Spring Boot?/' "$policy_a"
out_a="$work/a"
set +e
VERIFY_POLICY="$policy_a" bash "$SKILL/scripts/run.sh" --suite http --out "$out_a"
code_a=$?
set -e
[[ $code_a -eq 1 ]] || fail "a exit ${code_a}"
[[ $(result_of "$out_a" C06) == fail ]] || fail "a C06 $(result_of "$out_a" C06)"
ok "a C06 fail exit 1"

echo "selftest b: html without lesson-list"
fix="$work/fixture"
mkdir -p "$fix"
printf '<!DOCTYPE html><html><body><p>no list here</p></body></html>\n' > "$fix/root.body"
printf 'HTTP/1.1 200 OK\r\nContent-Type: text/html;charset=UTF-8\r\n\r\n' > "$fix/root.headers"
out_b="$work/b"
set +e
VERIFY_HTTP_FIXTURE="$fix" bash "$SKILL/scripts/run.sh" --suite http --out "$out_b"
code_b=$?
set -e
[[ $code_b -eq 1 ]] || fail "b exit ${code_b}"
[[ $(result_of "$out_b" C05) == fail ]] || fail "b C05 $(result_of "$out_b" C05)"
ok "b C05 fail"

echo "selftest c: fake secret in a temp repository"
repo="$work/secret-repo"
git init -q -b main "$repo"
prefix=$(printf '%s%s' gh p_)
field=$(printf '%s' token)
body=$(tr -dc 'A-Za-z0-9' </dev/urandom | head -c 36 || true)
[[ ${#body} -eq 36 ]] || fail "c token length"
value="${prefix}${body}"
printf '%s="%s"\n' "$field" "$value" > "$repo/leak.txt"
unset body
git -C "$repo" add leak.txt
GIT_AUTHOR_NAME=verify GIT_AUTHOR_EMAIL=verify@example.invalid \
  GIT_COMMITTER_NAME=verify GIT_COMMITTER_EMAIL=verify@example.invalid \
  git -C "$repo" commit -q -m fixture
out_c="$work/c"
set +e
VERIFY_SECRET_REPO="$repo" bash "$SKILL/scripts/run.sh" --suite docs --out "$out_c"
code_c=$?
set -e
[[ $code_c -eq 1 ]] || fail "c exit ${code_c}"
[[ $(result_of "$out_c" C13) == fail ]] || fail "c C13 $(result_of "$out_c" C13)"
if grep -R -I -F -q -- "$value" "$out_c"; then
  unset value
  fail "c secret remained in evidence"
fi
unset value
rm -rf "$repo" "$out_c"
ok "c C13 fail"

echo "selftest c2: lesson.js placeholder is not a secret"
repo2="$work/lesson-repo"
git init -q -b main "$repo2"
printf '%s\n' '        const token = "{" + field.name + "}";' > "$repo2/sample.js"
git -C "$repo2" add sample.js
GIT_AUTHOR_NAME=verify GIT_AUTHOR_EMAIL=verify@example.invalid \
  GIT_COMMITTER_NAME=verify GIT_COMMITTER_EMAIL=verify@example.invalid \
  git -C "$repo2" commit -q -m fixture
out_c2="$work/c2"
set +e
VERIFY_SECRET_REPO="$repo2" bash "$SKILL/scripts/run.sh" --suite docs --out "$out_c2"
code_c2=$?
set -e
[[ $code_c2 -eq 0 ]] || fail "c2 exit ${code_c2}"
[[ $(result_of "$out_c2" C13) == pass ]] || fail "c2 C13 $(result_of "$out_c2" C13)"
ok "c2 lesson placeholder is not a hit"

echo "selftest d: gitignore and AGENTS.md"
agents="$work/AGENTS.md"
cp "$REPO_ROOT/AGENTS.md" "$agents"
while [[ $(wc -l < "$agents" | tr -d ' ') -lt 151 ]]; do
  echo pad >> "$agents"
done
gi="$work/gitignore"
grep -v -E '^target/$' "$REPO_ROOT/.gitignore" > "$gi"
out_d="$work/d"
set +e
VERIFY_AGENTS_FILE="$agents" VERIFY_GITIGNORE_FILE="$gi" \
  bash "$SKILL/scripts/run.sh" --suite docs --out "$out_d"
code_d=$?
set -e
[[ $code_d -eq 1 ]] || fail "d exit ${code_d}"
[[ $(result_of "$out_d" C11) == fail ]] || fail "d C11 $(result_of "$out_d" C11)"
[[ $(result_of "$out_d" C12) == fail ]] || fail "d C12 $(result_of "$out_d" C12)"
ok "d C11 and C12 fail"

echo "selftest e: refused ports"
for port in 4813 5613 5614; do
  set +e
  out_e=$(bash "$SKILL/scripts/run.sh" --port "$port" --suite safety --out "$work/e-${port}" 2>&1)
  code_e=$?
  set -e
  [[ $code_e -eq 2 ]] || fail "e ${port} exit ${code_e}"
  [[ $out_e == *"refusing port ${port}"* ]] || fail "e ${port} message"
  [[ ! -f $(pid_file) ]] || fail "e ${port} created a pid file"
done
hold=$(pick_free_port)
start_holder "$hold"
set +e
out_e=$(bash "$SKILL/scripts/run.sh" --port "$hold" --suite safety --out "$work/e-busy" 2>&1)
code_e=$?
set -e
[[ $code_e -eq 2 ]] || fail "e busy exit ${code_e}"
[[ $out_e == *"refusing port ${hold}"* ]] || fail "e busy message"
pid_alive "$HOLDER_PID" || fail "e busy holder died"
[[ ! -f $(pid_file) ]] || fail "e busy created a pid file"
assert_our_server_stopped
stop_holder
ok "e exit 2"

echo "selftest f: same-name sleep survives teardown"
mkdir -p "$(run_dir)"
sleep 180 &
owned=$!
save_server_identity "$owned"
sleep 180 &
decoy=$!
bash "$SKILL/scripts/teardown.sh"
pid_alive "$owned" && fail "f owned sleep still alive"
pid_alive "$decoy" || fail "f decoy sleep died"
kill "$decoy" 2>/dev/null || true
wait "$decoy" 2>/dev/null || true
decoy=
ok "f decoy survived"

echo "selftest g: foreign pid is not killed"
sleep 180 &
victim=$!
extra_pids+=("$victim")
mkdir -p "$(run_dir)"
printf '%s\n' "$victim" > "$(pid_file)"
printf '1\n' > "$(starttime_file)"
printf 'not-ours\n' > "$(cmdline_file)"
bash "$SKILL/scripts/teardown.sh"
pid_alive "$victim" || fail "g foreign pid was killed"
kill "$victim" 2>/dev/null || true
wait "$victim" 2>/dev/null || true
extra_pids=()
clear_server_record
ok "g foreign pid survived"

echo "selftest h: second launch does not orphan the first server"
port_h=$(pick_free_port)
bash "$SKILL/scripts/launch.sh" --port "$port_h"
first_pid=$(tr -d '[:space:]' < "$(pid_file)")
port_h2=$(pick_free_port)
set +e
out_h=$(bash "$SKILL/scripts/launch.sh" --port "$port_h2" 2>&1)
code_h=$?
set -e
[[ $code_h -eq 2 ]] || fail "h second launch exit ${code_h}"
[[ $out_h == *"refusing launch"* ]] || fail "h missing refusal"
pid_alive "$first_pid" || fail "h first server died during second launch"
recorded=$(tr -d '[:space:]' < "$(pid_file)")
[[ $recorded == "$first_pid" ]] || fail "h pid file changed"
bash "$SKILL/scripts/teardown.sh"
pid_alive "$first_pid" && fail "h first server remained after teardown"
assert_our_server_stopped
ok "h second launch refused and teardown stopped the first"

echo "selftest i: lesson list boundaries"
headers='HTTP/1.1 200 OK\r\nContent-Type: text/html;charset=UTF-8\r\n\r\n'
mkdir -p "$work/zero-li" "$work/one-li" "$work/bad-link"
printf '%s\n' '<!DOCTYPE html><html><head><link rel="stylesheet" href="/app.css"></head><body><ul id="lesson-list"></ul></body></html>' > "$work/zero-li/root.body"
printf '%b' "$headers" > "$work/zero-li/root.headers"
printf '%s\n' '<!DOCTYPE html><html><head><link rel="stylesheet" href="/app.css"></head><body><ul id="lesson-list"><li><a href="/lessons/get-and-rest-controller">Get</a></li></ul></body></html>' > "$work/one-li/root.body"
printf '%b' "$headers" > "$work/one-li/root.headers"
printf '%s\n' '<!DOCTYPE html><html><body><ul id="lesson-list"><li><a href="/lessons/missing-lesson">Missing</a></li></ul></body></html>' > "$work/bad-link/root.body"
printf '%b' "$headers" > "$work/bad-link/root.headers"
run_http_fixture() {
  local fix=$1 out=$2
  set +e
  VERIFY_HTTP_FIXTURE="$fix" bash "$SKILL/scripts/run.sh" --suite http --out "$out" >/dev/null
  local code=$?
  set -e
  printf '%s' "$code"
}
code_zero=$(run_http_fixture "$work/zero-li" "$work/i-zero")
[[ $code_zero -eq 1 ]] || fail "i zero exit ${code_zero}"
[[ $(result_of "$work/i-zero" C05) == fail ]] || fail "i zero C05 $(result_of "$work/i-zero" C05)"
code_one=$(run_http_fixture "$work/one-li" "$work/i-one")
[[ $code_one -eq 0 ]] || fail "i one exit ${code_one}"
[[ $(result_of "$work/i-one" C05) == pass ]] || fail "i one C05 $(result_of "$work/i-one" C05)"
code_bad=$(run_http_fixture "$work/bad-link" "$work/i-bad")
[[ $code_bad -eq 1 ]] || fail "i bad link exit ${code_bad}"
[[ $(result_of "$work/i-bad" C05) == fail ]] || fail "i bad link C05 $(result_of "$work/i-bad" C05)"
ok "i zero fail, one pass, missing lesson fail"

echo "selftest j: policy arrays"
policy_lines="$work/policy-lines.json"
awk '
  $0 ~ /"agentsHeadings"/ {
    print "  \"agentsHeadings\": ["
    print "    \"スタック\","
    print "    \"コマンド\","
    print "    \"フォルダ\","
    print "    \"レイヤ\","
    print "    \"秘密情報\""
    print "  ],"
    next
  }
  { print }
' "$SKILL/policy.json" > "$policy_lines"
out_j="$work/j"
set +e
VERIFY_POLICY="$policy_lines" bash "$SKILL/scripts/run.sh" --suite docs --out "$out_j"
code_j=$?
set -e
[[ $code_j -eq 0 ]] || fail "j multiline exit ${code_j}"
[[ $(result_of "$out_j" C11) == pass ]] || fail "j C11 $(result_of "$out_j" C11)"
policy_empty="$work/policy-empty.json"
sed -E 's/"agentsHeadings": \[[^]]*\]/"agentsHeadings": []/' "$SKILL/policy.json" > "$policy_empty"
out_je="$work/je"
set +e
VERIFY_POLICY="$policy_empty" bash "$SKILL/scripts/run.sh" --suite docs --out "$out_je"
code_je=$?
set -e
[[ $code_je -eq 1 ]] || fail "j empty exit ${code_je}"
[[ $(result_of "$out_je" C11) == fail ]] || fail "j empty C11 $(result_of "$out_je" C11)"
ok "j multiline pass and empty fail"

echo "selftest k: C11 boundary is 150"
agents150="$work/AGENTS150.md"
cp "$REPO_ROOT/AGENTS.md" "$agents150"
while [[ $(wc -l < "$agents150" | tr -d ' ') -lt 150 ]]; do
  echo pad >> "$agents150"
done
[[ $(wc -l < "$agents150" | tr -d ' ') -eq 150 ]] || fail "k file is not 150 lines"
out_k="$work/k"
set +e
VERIFY_AGENTS_FILE="$agents150" bash "$SKILL/scripts/run.sh" --suite docs --out "$out_k"
code_k=$?
set -e
[[ $code_k -eq 0 ]] || fail "k 150 exit ${code_k}"
[[ $(result_of "$out_k" C11) == pass ]] || fail "k C11 $(result_of "$out_k" C11)"
ok "k 150 lines pass"

echo "selftest l: C02 boundary is 3"
write_reports() {
  local dir=$1 a=$2 b=$3 c=$4
  mkdir -p "$dir"
  printf '<testsuite name="com.motothon.learning.controller.HomeControllerTest" tests="%s" failures="0" errors="0" skipped="0"></testsuite>\n' "$a" > "$dir/TEST-com.motothon.learning.controller.HomeControllerTest.xml"
  printf '<testsuite name="com.motothon.learning.controller.HelloControllerTest" tests="%s" failures="0" errors="0" skipped="0"></testsuite>\n' "$b" > "$dir/TEST-com.motothon.learning.controller.HelloControllerTest.xml"
  printf '<testsuite name="com.motothon.learning.service.HelloServiceTest" tests="%s" failures="0" errors="0" skipped="0"></testsuite>\n' "$c" > "$dir/TEST-com.motothon.learning.service.HelloServiceTest.xml"
}
c02_result() {
  local reports=$1 out=$2
  mkdir -p "$out"
  OUT="$out" VERIFY_SUREFIRE_DIR="$reports" bash -c '
    set -eu
    source "$1/scripts/lib/common.sh"
    source "$1/scripts/checks.d/10-build.sh"
    mkdir -p "$OUT"
    check_c02
  ' bash "$SKILL"
  sed -n 's/.*"id":"C02","result":"\([^"]*\)".*/\1/p' "$out/checks.ndjson"
}
write_reports "$work/reports3" 1 1 1
write_reports "$work/reports2" 1 1 0
[[ $(c02_result "$work/reports3" "$work/c02-pass") == pass ]] || fail "l 3 tests did not pass"
[[ $(c02_result "$work/reports2" "$work/c02-fail") == fail ]] || fail "l 2 tests did not fail"
ok "l 3 pass and 2 fail"

echo "selftest m: a rebuilt jar is what the server runs"
copy="$work/app-copy"
git clone --no-local "$REPO_ROOT" "$copy"
copy_hello="$copy/src/main/java/com/motothon/learning/service/HelloService.java"
orig_hello="$REPO_ROOT/src/main/java/com/motothon/learning/service/HelloService.java"
grep -F -q 'Hello, Spring Boot!' "$copy_hello" || fail "m copy missing greeting"
sed -i 's/Hello, Spring Boot!/Hello, rebuilt jar/' "$copy_hello"
grep -F -q 'Hello, Spring Boot!' "$orig_hello" || fail "m original source changed"
out_m="$work/m"
set +e
env -u REPO_ROOT -u SKILL_ROOT bash "$copy/.cursor/skills/verify-springboot-learning/scripts/run.sh" --suite http --out "$out_m"
code_m=$?
set -e
grep -F -q 'Hello, Spring Boot!' "$orig_hello" || fail "m original source changed"
if [[ -f $REPO_ROOT/target/springboot-learning-0.0.1-SNAPSHOT.jar ]] \
    && unzip -p "$REPO_ROOT/target/springboot-learning-0.0.1-SNAPSHOT.jar" BOOT-INF/classes/com/motothon/learning/service/HelloService.class | grep -a -F 'Hello, rebuilt jar' >/dev/null; then
  fail "m original jar contains the rebuilt greeting"
fi
[[ $code_m -eq 1 ]] || fail "m exit ${code_m}"
[[ $(result_of "$out_m" C06) == fail ]] || fail "m C06 $(result_of "$out_m" C06)"
ok "m changed source fails C06"

bash "$SKILL/scripts/cleanup.sh"
after=$(git status --porcelain)
[[ $before == "$after" ]] || fail "worktree changed"
assert_our_server_stopped
pid_alive "$other_pid" || fail "other jar was stopped"
port_in_use "$other_port" || fail "other jar released its port"
echo "selftest passed"
exit 0
