#!/usr/bin/env bash

clean_build_path() {
  local target_path="$1"
  local attempt

  for attempt in 1 2 3; do
    rm -rf "$target_path"
    if [[ ! -e "$target_path" ]]; then
      return 0
    fi
    sleep 0.1
  done

  rm -rf "$target_path"
  if [[ -e "$target_path" ]]; then
    echo "failed to remove build path: $target_path" >&2
    return 1
  fi
}
