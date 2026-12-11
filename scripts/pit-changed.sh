#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 1 || -z ${1:-} ]]; then
  echo "usage: scripts/pit-changed.sh <base-ref> [maven-args...]" >&2
  exit 2
fi

base=$1
shift

root=$(git rev-parse --show-toplevel)
cd "$root"

if ! git rev-parse --verify --quiet "${base}^{commit}" >/dev/null; then
  echo "base ref not found: ${base}" >&2
  exit 2
fi

classes=()
patterns=()
while IFS= read -r class; do
  [[ -z $class ]] && continue
  classes+=("$class")
  patterns+=("$class" "${class}"'$*')
done < <(
  git -c core.quotepath=false diff --name-only --diff-filter=ACMR "${base}...HEAD" -- src/main/java \
    | while IFS= read -r file; do
        [[ $file == *.java && -f $file ]] || continue
        rel=${file#src/main/java/}
        rel=${rel%.java}
        printf '%s\n' "${rel//\//.}"
      done \
    | sort -u
)

if [[ ${#classes[@]} -eq 0 ]]; then
  echo "PIT targets: 0"
  exit 0
fi

joined=$(IFS=,; printf '%s' "${patterns[*]}")
echo "PIT targets: ${#classes[@]}"
printf '  %s\n' "${patterns[@]}"

rm -rf target/pit-reports
set +e
./mvnw -B -Ppit test-compile org.pitest:pitest-maven:mutationCoverage -DtargetClasses="${joined}" "$@"
status=$?
set -e

print_survivors() {
  local report="target/pit-reports/mutations.xml"
  if [[ ! -f $report ]]; then
    if [[ $status -ne 0 ]]; then
      echo "PIT failed: exit ${status}"
      echo "失敗: Maven は変異の報告を出さずに終了した"
      return 0
    fi
    echo "PIT mutations: generated=0 killed=0 survived=0 no_coverage=0"
    echo "生き残った変異: 0"
    return 0
  fi
  if ! command -v python3 >/dev/null 2>&1; then
    echo "PIT report: ${report}"
    return 0
  fi
  python3 - "$report" <<'PY'
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
rows = []
killed = survived = uncovered = 0
mutations = list(root.findall("mutation"))
for mutation in mutations:
    status = mutation.get("status") or ""
    if status == "KILLED":
        killed += 1
    elif status == "SURVIVED":
        survived += 1
    elif status == "NO_COVERAGE":
        uncovered += 1
    if status not in ("SURVIVED", "NO_COVERAGE"):
        continue
    mutator = mutation.findtext("mutator") or ""
    rows.append(
        f"{status} {mutation.findtext('mutatedClass')} "
        f"{mutation.findtext('lineNumber')} {mutator.rsplit('.', 1)[-1]}"
    )
print(
    f"PIT mutations: generated={len(mutations)} killed={killed} "
    f"survived={survived} no_coverage={uncovered}"
)
print(f"生き残った変異: {len(rows)}")
for row in rows:
    print(row)
PY
  if [[ $status -ne 0 ]]; then
    echo "PIT failed: exit ${status}"
  fi
}

if [[ -n ${GITHUB_STEP_SUMMARY:-} ]]; then
  print_survivors | tee -a "$GITHUB_STEP_SUMMARY"
else
  print_survivors
fi

exit "$status"
