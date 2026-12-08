#!/usr/bin/env bash
# Publishes the small images the Coolify Compose files pull besides the Java servers (Caddy with its routes, the Python
# helpers of the Control Plane, Community Node and Directory), so Coolify builds nothing.
#   publish-helper-images.sh <image prefix> <tag> [<more tags>...]
set -euo pipefail
prefix="$1"
shift
tags=()
for tag in "$@"; do
  tags+=(--tag "PLACEHOLDER:${tag}")
done

# name|build context|Dockerfile (relative to the context)
images=(
  "control-plane-caddy|server/control-plane|Dockerfile.coolify-caddy"
  "community-node-caddy|server/community-node|Dockerfile.coolify-caddy"
  "directory-register|server/installer/app|directory-registration/Dockerfile"
  "directory-sync|server/installer/app|directory-sync/Dockerfile"
  "central-directory|server/control-plane-directory|Dockerfile.coolify"
  "directory-caddy|server/control-plane-directory|Dockerfile.coolify-caddy"
)

for entry in "${images[@]}"; do
  IFS='|' read -r name context dockerfile <<< "${entry}"
  image="${prefix}-${name}"
  docker buildx build \
    --platform linux/amd64,linux/arm64 \
    --file "${context}/${dockerfile}" \
    --label "org.opencontainers.image.source=https://github.com/${GITHUB_REPOSITORY}" \
    --label "org.opencontainers.image.revision=${GITHUB_SHA}" \
    --provenance=false \
    --push \
    "${tags[@]/PLACEHOLDER/${image}}" \
    "${context}"
  echo "Published ${image}: $*"
done
