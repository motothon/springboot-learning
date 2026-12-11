#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"
bash "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/teardown.sh" || true
rm -rf "$(run_dir)"
exit 0
