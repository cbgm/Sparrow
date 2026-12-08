#!/bin/sh
# Restores one backup archive of backup-sparrow.sh into a Docker volume.
#   restore-sparrow.sh <archive.tar.gz> <volume>
# Stop the server that uses the volume first (Coolify: Stop on the resource; installer: Stop). The volume is created
# if it does not exist; an existing volume must be empty, unless --replace is given, which deletes its content first.
set -eu
replace=false
if [ "${1:-}" = "--replace" ]; then replace=true; shift; fi
archive="${1:?archive.tar.gz missing}"
volume="${2:?volume name missing}"
[ -f "$archive" ] || { echo "No such file: $archive" >&2; exit 1; }

if docker ps --filter "volume=$volume" --format '{{.Names}}' | grep -q .; then
  echo "A running container uses $volume. Stop that server first." >&2
  exit 1
fi
docker volume create "$volume" >/dev/null
folder=$(cd "$(dirname "$archive")" && pwd)
file=$(basename "$archive")
docker run --rm -e REPLACE="$replace" -v "$volume":/data -v "$folder":/backup:ro alpine sh -c '
  if [ -n "$(ls -A /data)" ]; then
    if [ "$REPLACE" = true ]; then find /data -mindepth 1 -delete
    else echo "The volume is not empty; add --replace to overwrite it." >&2; exit 1; fi
  fi
  tar xzf "/backup/'"$file"'" -C /data'
echo "Restored $file into $volume. Start the server again."
