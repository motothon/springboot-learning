register C01 build noapp check_c01 "./mvnw -B verify exits 0"
register C02 build noapp check_c02 "surefire runs the three classes with no failures"
register C03 build noapp check_c03 "git status --porcelain is empty after verify"
register C04 build noapp check_c04 "Boot, java.version, and the running JDK match policy"

check_c01() {
  local log="$OUT/verify.log"
  note_command "./mvnw -B verify"
  set +e
  ./mvnw -B verify > "$log" 2>&1
  local code=$?
  set -e
  if [[ $code -eq 0 ]]; then
    record C01 pass "exit 0" "exit ${code}" "verify.log" "" "./mvnw -B verify" "$code"
  else
    record C01 fail "exit 0" "exit ${code}" "verify.log" "see verify.log" "./mvnw -B verify" "$code"
  fi
}

xml_attr() {
  local name=$1 file=$2
  sed -n "s/.*[[:space:]]${name}=\"\\([^\"]*\\)\".*/\\1/p" "$file" | head -n 1 || true
}

check_c02() {
  local reports="${VERIFY_SUREFIRE_DIR:-$REPO_ROOT/target/surefire-reports}"
  mkdir -p "$OUT/surefire"
  if [[ -d $reports ]]; then
    cp -a "$reports"/. "$OUT/surefire/" 2>/dev/null || true
  fi
  local min classes missing=() total=0 failures=0 errors=0 skipped=0
  min=$(policy_get minTests)
  if ! classes=$(policy_array testClasses) || [[ -z $classes ]]; then
    record C02 fail "3 classes, tests>=${min}, failures=0, errors=0, skipped=0" "testClasses empty or unreadable" "policy.json" "" "policy.json" "0"
    return
  fi
  while IFS= read -r class; do
    [[ -n $class ]] || continue
    local found
    found=$(find "$reports" -name "TEST-*${class}.xml" 2>/dev/null | head -n 1 || true)
    if [[ -z $found ]]; then
      missing+=("$class")
    fi
  done <<< "$classes"
  local xml tests f e s
  shopt -s nullglob
  for xml in "$reports"/TEST-*.xml; do
    tests=$(xml_attr tests "$xml")
    f=$(xml_attr failures "$xml")
    e=$(xml_attr errors "$xml")
    s=$(xml_attr skipped "$xml")
    total=$((total + ${tests:-0}))
    failures=$((failures + ${f:-0}))
    errors=$((errors + ${e:-0}))
    skipped=$((skipped + ${s:-0}))
  done
  shopt -u nullglob
  local actual="tests=${total} failures=${failures} errors=${errors} skipped=${skipped}"
  if [[ ${#missing[@]} -gt 0 ]]; then
    actual="${actual} missing=${missing[*]}"
  fi
  if [[ ${#missing[@]} -eq 0 && $total -ge $min && $failures -eq 0 && $errors -eq 0 && $skipped -eq 0 ]]; then
    record C02 pass "3 classes, tests>=${min}, failures=0, errors=0, skipped=0" "$actual" "surefire/" "" "surefire XML" "$total"
  else
    record C02 fail "3 classes, tests>=${min}, failures=0, errors=0, skipped=0" "$actual" "surefire/" "" "surefire XML" "$total"
  fi
}

check_c03() {
  local porcelain
  porcelain=$(git status --porcelain)
  if [[ -z $porcelain ]]; then
    record C03 pass "empty" "empty" "" "" "git status --porcelain" "0"
  else
    record C03 fail "empty" "$porcelain" "" "" "git status --porcelain" ""
  fi
}

check_c04() {
  local boot java_ver pom_ok=0 jdk_ok=0
  boot=$(policy_get bootVersion)
  java_ver=$(policy_get javaVersion)
  if grep -F -q "<version>${boot}</version>" pom.xml \
      && grep -F -q "<java.version>${java_ver}</java.version>" pom.xml; then
    pom_ok=1
  fi
  if java -version 2>&1 | grep -E "version \"${java_ver}([. ]|$)" >/dev/null; then
    jdk_ok=1
  fi
  local actual="pom=${pom_ok} jdk=${jdk_ok} boot=${boot} java=${java_ver}"
  if [[ $pom_ok -eq 1 && $jdk_ok -eq 1 ]]; then
    record C04 pass "boot ${boot}, java.version ${java_ver}, JDK ${java_ver}" "$actual" "pom.xml" "" "pom.xml and java -version" "$java_ver"
  else
    record C04 fail "boot ${boot}, java.version ${java_ver}, JDK ${java_ver}" "$actual" "pom.xml" "" "pom.xml and java -version" "$java_ver"
  fi
}
