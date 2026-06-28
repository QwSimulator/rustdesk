#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
BUILD_DIR="$ROOT_DIR/build/classes"

# shellcheck source=/dev/null
source "$ROOT_DIR/scripts/lib/build-cleanup.sh"

clean_build_path "$BUILD_DIR"
mkdir -p "$BUILD_DIR"

find "$ROOT_DIR/src/main/java" -name '*.java' -print0 \
  | xargs -0 javac -d "$BUILD_DIR"
java -cp "$BUILD_DIR" com.rustdesk.rewrite.app.RustDeskJavaRewriteApp "$@"
