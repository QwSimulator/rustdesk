#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
CLASSES_DIR="$ROOT_DIR/build/package-classes"
DIST_DIR="$ROOT_DIR/build/dist"
DIST_JAR="$DIST_DIR/rustdesk-java-rewrite.jar"
MANIFEST_FILE="$ROOT_DIR/build/manifest.mf"

# shellcheck source=/dev/null
source "$ROOT_DIR/scripts/lib/build-cleanup.sh"

clean_build_path "$CLASSES_DIR"
clean_build_path "$DIST_DIR"
mkdir -p "$CLASSES_DIR" "$DIST_DIR"

find "$ROOT_DIR/src/main/java" -name '*.java' -print0 \
  | xargs -0 javac -d "$CLASSES_DIR"

cat >"$MANIFEST_FILE" <<'MANIFEST'
Manifest-Version: 1.0
Main-Class: com.rustdesk.rewrite.app.RustDeskJavaRewriteApp

MANIFEST

jar --create --file "$DIST_JAR" --manifest "$MANIFEST_FILE" -C "$CLASSES_DIR" .

echo "$DIST_JAR"
