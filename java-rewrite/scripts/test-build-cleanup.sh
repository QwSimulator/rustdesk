#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=/dev/null
source "$ROOT_DIR/scripts/lib/build-cleanup.sh"

TEMP_ROOT="$(mktemp -d)"
trap 'rm -rf "$TEMP_ROOT"' EXIT

TARGET_DIR="$TEMP_ROOT/build/test-classes"
mkdir -p "$TARGET_DIR"
printf 'metadata' > "$TARGET_DIR/.DS_Store"
printf 'class-bytes' > "$TARGET_DIR/Example.class"

clean_build_path "$TARGET_DIR"

if [[ -e "$TARGET_DIR" ]]; then
  echo "clean_build_path left target directory behind" >&2
  exit 1
fi

mkdir -p "$TARGET_DIR"
printf 'metadata' > "$TARGET_DIR/.DS_Store"
clean_build_path "$TARGET_DIR"

if [[ -e "$TARGET_DIR" ]]; then
  echo "clean_build_path left metadata-only directory behind" >&2
  exit 1
fi

(
  STUB_TARGET="$TEMP_ROOT/build/stubborn"
  mkdir -p "$STUB_TARGET"
  rm() {
    return 0
  }

  if clean_build_path "$STUB_TARGET" 2>/dev/null; then
    echo "clean_build_path succeeded even though target still existed" >&2
    exit 1
  fi
)

REAL_BUILD_DIR="$ROOT_DIR/build"
mkdir -p "$REAL_BUILD_DIR/clean-script-test"
printf 'metadata' > "$REAL_BUILD_DIR/clean-script-test/.DS_Store"
"$ROOT_DIR/scripts/clean.sh"

if [[ -e "$REAL_BUILD_DIR" ]]; then
  echo "clean.sh left build directory behind" >&2
  exit 1
fi
