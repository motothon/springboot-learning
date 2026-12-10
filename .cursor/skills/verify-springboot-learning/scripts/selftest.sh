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
no_jar() {
  if ps -eo args= | grep -F 'java -jar' | grep -v grep >/dev/null; then
    fail "java -jar is running"
  fi
}

work=$(mktemp -d)
decoy=
trap 'stop_holder || true; if [[ -n ${decoy:-} ]]; then kill "$decoy" 2>/dev/null || true; fi; bash "$SKILL/scripts/teardown.sh" || true; rm -rf "$work"' EXIT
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
(
  body=$(tr -dc 'A-Za-z0-9' </dev/urandom | head -c 36 || true)
  [[ ${#body} -eq 36 ]]
  printf '%s=%s\n' "$field" "${prefix}${body}" > "$repo/leak.txt"
)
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
if grep -F "$prefix" "$out_c/checks.tsv" >/dev/null; then
  fail "c left the token in checks.tsv"
fi
rm -rf "$repo" "$out_c"
ok "c C13 fail"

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
no_jar
stop_holder
ok "e exit 2"

echo "selftest f: same-name sleep survives teardown"
mkdir -p "$(run_dir)"
sleep 180 &
owned=$!
printf '%s\n' "$owned" > "$(pid_file)"
sleep 180 &
decoy=$!
bash "$SKILL/scripts/teardown.sh"
pid_alive "$owned" && fail "f owned sleep still alive"
pid_alive "$decoy" || fail "f decoy sleep died"
kill "$decoy" 2>/dev/null || true
wait "$decoy" 2>/dev/null || true
decoy=
ok "f decoy survived"

bash "$SKILL/scripts/cleanup.sh"
after=$(git status --porcelain)
[[ $before == "$after" ]] || fail "worktree changed"
no_jar
echo "selftest passed"
exit 0
