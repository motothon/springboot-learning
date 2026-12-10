register C09 docs noapp check_c09 "README has the startup headings, links, and commands"
register C10 docs noapp check_c10 "README links return HTTP 200"
register C11 docs noapp check_c11 "AGENTS.md stays within the line limit and names the stack"
register C12 docs noapp check_c12 ".gitignore lists target/ and verification-artifacts/"
register C13 docs noapp check_c13 "secret scan of every commit"
register C14 docs noapp check_c14 "mvnw is executable and pins Maven 3.10.2"

check_c09() {
  local readme="$REPO_ROOT/README.md" missing=() headings snippets
  local heading snippet url
  if ! headings=$(policy_array readmeHeadings) || [[ -z $headings ]]; then
    record C09 fail "8 headings, 2 links, startup strings" "readmeHeadings empty or unreadable" "policy.json" "" "policy.json" "0"
    return
  fi
  if ! snippets=$(policy_array readmeSnippets) || [[ -z $snippets ]]; then
    record C09 fail "8 headings, 2 links, startup strings" "readmeSnippets empty or unreadable" "policy.json" "" "policy.json" "0"
    return
  fi
  while IFS= read -r heading; do
    [[ -n $heading ]] || continue
    grep -F -q -x "## ${heading}" "$readme" || missing+=("heading:${heading}")
  done <<< "$headings"
  while IFS= read -r snippet; do
    [[ -n $snippet ]] || continue
    grep -F -q -- "$snippet" "$readme" || missing+=("snippet:${snippet}")
  done <<< "$snippets"
  for url in "$(policy_get temurinUrl)" "$(policy_get gitUrl)"; do
    grep -F -q -- "$url" "$readme" || missing+=("url:${url}")
  done
  if [[ ${#missing[@]} -eq 0 ]]; then
    record C09 pass "8 headings, 2 links, startup strings" "complete" "README.md" "" "README.md" "8"
  else
    record C09 fail "8 headings, 2 links, startup strings" "${missing[*]}" "README.md" "" "README.md" "${#missing[@]}"
  fi
}

check_c10() {
  if [[ ${OFFLINE:-0} == 1 ]]; then
    record C10 skipped "HTTP 200" "not requested" "" "--offline" "curl links" ""
    return 0
  fi
  local url code failed=() codes=()
  for url in "$(policy_get temurinUrl)" "$(policy_get gitUrl)"; do
    note_command "curl -I -L ${url}"
    code=$(curl -sS -o /dev/null -w '%{http_code}' -L --max-time 30 -A "springboot-learning-verify" "$url" || true)
    codes+=("${code}")
    [[ $code == "200" ]] || failed+=("${url}:${code}")
  done
  local actual="${codes[*]}"
  if [[ ${#failed[@]} -eq 0 ]]; then
    record C10 pass "200 200" "$actual" "" "" "curl -L" "$actual"
  else
    record C10 fail "200 200" "${failed[*]}" "" "" "curl -L" "$actual"
  fi
}

check_c11() {
  local file max lines heading missing=() headings needles
  file=$(agents_file)
  max=$(policy_get agentsMaxLines)
  lines=$(wc -l < "$file" | tr -d ' ')
  if ! headings=$(policy_array agentsHeadings) || [[ -z $headings ]]; then
    record C11 fail "lines<=${max} and 5 headings" "agentsHeadings empty or unreadable" "policy.json" "" "policy.json" "$lines"
    return
  fi
  if ! needles=$(policy_array agentsNeedles) || [[ -z $needles ]]; then
    record C11 fail "lines<=${max} and 5 headings" "agentsNeedles empty or unreadable" "policy.json" "" "policy.json" "$lines"
    return
  fi
  while IFS= read -r heading; do
    [[ -n $heading ]] || continue
    grep -F -q -x "## ${heading}" "$file" || missing+=("$heading")
  done <<< "$headings"
  local needle
  while IFS= read -r needle; do
    [[ -n $needle ]] || continue
    grep -F -q -- "$needle" "$file" || missing+=("$needle")
  done <<< "$needles"
  local actual="lines=${lines} missing=${missing[*]:-none}"
  if [[ $lines -le $max && ${#missing[@]} -eq 0 ]]; then
    record C11 pass "lines<=${max} and 5 headings" "$actual" "AGENTS.md" "" "AGENTS.md" "$lines"
  else
    record C11 fail "lines<=${max} and 5 headings" "$actual" "AGENTS.md" "" "AGENTS.md" "$lines"
  fi
}

check_c12() {
  local file missing=()
  file=$(gitignore_file)
  grep -E -q '^target/$' "$file" || missing+=("target/")
  grep -E -q '^verification-artifacts/$' "$file" || missing+=("verification-artifacts/")
  if [[ ${#missing[@]} -eq 0 ]]; then
    record C12 pass "target/ and verification-artifacts/" "both present" ".gitignore" "" ".gitignore" "2"
  else
    record C12 fail "target/ and verification-artifacts/" "missing ${missing[*]}" ".gitignore" "" ".gitignore" "${#missing[@]}"
  fi
}

load_secret_parts() {
  [[ -n ${SEC_GH:-} ]] && return 0
  SEC_GH=$(printf '%s%s' gh p_)
  SEC_PAT=$(printf '%s%s%s' git hub_ pat_)
  SEC_CLOUD=$(printf '%s%s' AK IA)
  SEC_PRIV=$(printf '%s%s' PRI VATE)
  SEC_GAP=$(printf ' %s' KEY)
}

line_has_hard_secret() {
  local line=$1
  load_secret_parts
  [[ $line == *"$SEC_GH"* || $line == *"$SEC_PAT"* || $line == *"$SEC_CLOUD"* || $line == *"${SEC_PRIV}${SEC_GAP}"* ]]
}

line_allowed() {
  local line=$1 rule path needle
  while IFS= read -r rule; do
    [[ -n $rule ]] || continue
    path=${rule%%:*}
    needle=${rule#*:}
    [[ $line == "${path}:"* || $line == *":${path}:"* ]] || continue
    [[ $line == *"$needle"* ]] || continue
    line_has_hard_secret "$line" && continue
    return 0
  done < <(policy_array secretAllowlist)
  return 1
}

redact_hit() {
  local line=$1 rest path lineno content joined lower
  local rules=()
  load_secret_parts
  rest=$line
  if [[ $rest =~ ^[0-9a-f]{7,}: ]]; then
    rest=${rest#*:}
  fi
  if [[ ! $rest =~ ^(.+):([0-9]+):(.*)$ ]]; then
    printf 'unparsed:redacted\n'
    return 0
  fi
  path=${BASH_REMATCH[1]}
  lineno=${BASH_REMATCH[2]}
  content=${BASH_REMATCH[3]}
  [[ $content == *"$SEC_GH"* ]] && rules+=(access-token)
  [[ $content == *"$SEC_PAT"* ]] && rules+=(fine-grained-token)
  [[ $content == *"$SEC_CLOUD"* ]] && rules+=(access-key)
  [[ $content == *"${SEC_PRIV}${SEC_GAP}"* ]] && rules+=(private-key)
  lower=$(printf '%s' "$content" | tr '[:upper:]' '[:lower:]')
  [[ $lower =~ (^|[^a-z0-9_])password[[:space:]]*= ]] && rules+=(assignment-password)
  [[ $lower =~ (^|[^a-z0-9_])secret[[:space:]]*= ]] && rules+=(assignment-secret)
  [[ $lower =~ (^|[^a-z0-9_])token[[:space:]]*= ]] && rules+=(assignment-token)
  [[ $lower =~ (^|[^a-z0-9_])api_key[[:space:]]*= ]] && rules+=(assignment-api-key)
  if [[ ${#rules[@]} -eq 0 ]]; then
    rules+=(match)
  fi
  joined=$(IFS=,; printf '%s' "${rules[*]}")
  printf '%s:%s:%s\n' "$path" "$lineno" "$joined"
}

check_c13() {
  local repo raw filtered pattern revs tool
  repo=$(secret_repo)
  raw=$(mktemp)
  filtered=$(mktemp)
  tool="git-grep"
  load_secret_parts
  dq='"'
  sq="'"
  quoted="(password|secret|token|api_key)[[:space:]]*=[[:space:]]*(${dq}[^${dq}]{16,}${dq}|${sq}[^${sq}]{16,}${sq})"
  pattern="${SEC_GH}|${SEC_PAT}|${SEC_CLOUD}|-----BEGIN ([A-Z0-9]+ )*${SEC_PRIV}${SEC_GAP}-----|${quoted}"
  if command -v gitleaks >/dev/null 2>&1; then
    tool="gitleaks"
    note_command "gitleaks detect --source ${repo}"
    set +e
    gitleaks detect --source "$repo" --redact --no-banner --exit-code 1 > "$raw" 2>&1
    local grc=$?
    set -e
    if [[ $grc -eq 0 ]]; then
      printf 'tool: gitleaks\n' > "$OUT/secret-scan.txt"
      rm -f "$raw" "$filtered"
      record C13 pass "no secrets" "hits=0" "secret-scan.txt" "tool=gitleaks" "gitleaks" "0"
      return 0
    fi
  else
    note_command "git grep -I -i -E"
    revs=$(git -C "$repo" rev-list HEAD)
    if [[ -n $revs ]]; then
      git -C "$repo" grep -I -i -E -n "$pattern" $revs > "$raw" || true
    fi
    git -C "$repo" grep -I -i -E -n "$pattern" >> "$raw" || true
  fi
  : > "$filtered"
  local line
  while IFS= read -r line || [[ -n $line ]]; do
    [[ -n $line ]] || continue
    if line_allowed "$line"; then
      continue
    fi
    redact_hit "$line" >> "$filtered"
  done < "$raw"
  sort -u "$filtered" -o "$filtered"
  {
    printf 'tool: %s\n' "$tool"
    if [[ -s $filtered ]]; then
      cat "$filtered"
    fi
  } > "$OUT/secret-scan.txt"
  local hits
  hits=$(grep -c . "$filtered" || true)
  rm -f "$raw" "$filtered"
  if [[ ${hits:-0} -eq 0 ]]; then
    record C13 pass "no secrets" "hits=0" "secret-scan.txt" "tool=${tool}" "$tool" "0"
  else
    record C13 fail "no secrets" "hits=${hits}" "secret-scan.txt" "tool=${tool}" "$tool" "$hits"
  fi
}

check_c14() {
  local mode url_ok=0 mode_ok=0 pinned
  mode=$(git ls-files -s -- mvnw | awk '{print $1}')
  [[ $mode == "100755" ]] && mode_ok=1
  pinned=$(policy_get distributionUrl)
  grep -F -q "$pinned" "$REPO_ROOT/.mvn/wrapper/maven-wrapper.properties" && url_ok=1
  local actual="mode=${mode:-missing} url=${url_ok}"
  if [[ $mode_ok -eq 1 && $url_ok -eq 1 ]]; then
    record C14 pass "100755 and ${pinned}" "$actual" "mvnw" "" "git ls-files and maven-wrapper.properties" "$mode"
  else
    record C14 fail "100755 and ${pinned}" "$actual" "mvnw" "" "git ls-files and maven-wrapper.properties" "${mode:-missing}"
  fi
}
