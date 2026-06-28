#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"

# shellcheck source=/dev/null
source "$ROOT_DIR/scripts/lib/build-cleanup.sh"

clean_build_path "$ROOT_DIR/build"
