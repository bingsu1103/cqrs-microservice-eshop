#!/usr/bin/env bash
set -euo pipefail

: "${DOCKERHUB_NAMESPACE:?Set DOCKERHUB_NAMESPACE to the Docker Hub organization or username}"
: "${GITHUB_SHA:?Set GITHUB_SHA to the commit being packaged}"

if [[ ! "$DOCKERHUB_NAMESPACE" =~ ^[a-z0-9][a-z0-9_-]*$ || ! "$GITHUB_SHA" =~ ^[0-9a-f]{40}$ ]]; then
  echo "Invalid Docker Hub namespace or release commit." >&2
  exit 1
fi

scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
mkdir -p release
images="$scratch/images.json"
printf '{}\n' > "$images"

while IFS=$'\t' read -r service runtime; do
  repository="docker.io/$DOCKERHUB_NAMESPACE/eshop-$service"
  docker buildx build --platform linux/amd64 --push \
    --file "deploy/images/$runtime.Dockerfile" \
    --label "org.opencontainers.image.revision=$GITHUB_SHA" \
    --tag "$repository:$GITHUB_SHA" \
    --metadata-file "$scratch/metadata.json" "dist/$service"
  digest=$(jq -er '."containerimage.digest" | select(test("^sha256:[0-9a-f]{64}$"))' "$scratch/metadata.json")
  jq --arg service "$service" --arg ref "$repository@$digest" '. + {($service): $ref}' \
    "$images" > "$scratch/next.json"
  mv "$scratch/next.json" "$images"
done < <(jq -r 'to_entries[] | [.key, (if .value.node then "storefront" else "java" end)] | @tsv' deploy/services.json)

jq --arg commit "$GITHUB_SHA" '{commit: $commit, images: .}' "$images" > release/images.json
