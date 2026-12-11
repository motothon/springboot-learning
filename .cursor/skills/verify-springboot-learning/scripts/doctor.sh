#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"
cd "$REPO_ROOT"

fail=0

if java -version 2>&1 | grep -E 'version "21([. ]|$)' >/dev/null; then
  echo "jdk: pass"
else
  echo "jdk: fail"
  fail=1
fi

if command -v curl >/dev/null 2>&1; then
  echo "curl: pass"
else
  echo "curl: fail"
  fail=1
fi

if command -v git >/dev/null 2>&1; then
  echo "git: pass"
else
  echo "git: fail"
  fail=1
fi

if [[ -x mvnw ]]; then
  echo "mvnw: pass"
else
  echo "mvnw: fail"
  fail=1
fi

if port=$(pick_free_port); then
  echo "port: pass ${port}"
else
  echo "port: fail"
  fail=1
fi

if command -v gitleaks >/dev/null 2>&1; then
  echo "gitleaks: present"
else
  echo "gitleaks: absent"
fi

if [[ $fail -ne 0 ]]; then
  exit 2
fi
exit 0
