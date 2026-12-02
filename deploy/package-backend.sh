#!/usr/bin/env bash
set -euo pipefail
shopt -s nullglob

while IFS=$'\t' read -r service suffix; do
  if [[ -n "$suffix" ]]; then
    jars=("$service"/target/"$service"-*"$suffix".jar)
  else
    jars=("$service"/target/"$service"-*.jar)
  fi
  if [[ ${#jars[@]} != 1 ]]; then
    echo "Expected one runnable JAR for $service, found ${#jars[@]}." >&2
    exit 1
  fi
  mkdir -p "dist/$service"
  cp "${jars[0]}" "dist/$service/app.jar"
done < <(jq -r 'to_entries[] | select(.value.node != true) | [.key, (.value.jar_suffix // "")] | @tsv' deploy/services.json)
