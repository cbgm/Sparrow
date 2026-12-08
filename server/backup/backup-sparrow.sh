#!/bin/sh
# Backs up what a Sparrow server cannot recreate: the Directory's signing key and registrations, the phone verifier's
# keys, the Control Plane's root identity and every Community Node's identity. Databases and attachments are left out;
# they are large and fill again as apps and servers register.
#
# Works for Coolify (volumes named <resource-uuid>_<name>) and the installer (sparrow-..._<name>, plus the
# Control Plane's secrets folder). Writes one .tar.gz per volume into BACKUP_FOLDER (default /root/backups) and keeps
# KEEP_DAYS days (default 14). Run it as root on the server, for example every night from cron:
#   17 3 * * * /root/backup-sparrow.sh
set -eu
BACKUP_FOLDER="${BACKUP_FOLDER:-/root/backups}"
KEEP_DAYS="${KEEP_DAYS:-14}"
VOLUMES='(directory-state|phone-verifier-state|registry-identity|registry-authority|node-identity)$'

mkdir -p "$BACKUP_FOLDER"
chmod 700 "$BACKUP_FOLDER"
day=$(date +%F)
count=0
for volume in $(docker volume ls --format '{{.Name}}' | grep -E "$VOLUMES"); do
  docker run --rm -v "$volume":/data:ro -v "$BACKUP_FOLDER":/backup alpine \
    tar czf "/backup/$volume-$day.tar.gz" -C /data .
  count=$((count + 1))
done

# Installer: the Control Plane's root identity also lives in the server folder.
for secrets in $(find /root /home -maxdepth 5 -type d -path '*/control-plane/secrets' 2>/dev/null); do
  name=$(echo "$secrets" | tr '/ ' '__' | sed 's/^_//')
  tar czf "$BACKUP_FOLDER/$name-$day.tar.gz" -C "$secrets" .
  count=$((count + 1))
done

find "$BACKUP_FOLDER" -name '*.tar.gz' -mtime +"$KEEP_DAYS" -delete
echo "Sparrow backup: $count archives in $BACKUP_FOLDER"
[ "$count" -gt 0 ] || { echo "No Sparrow volumes found" >&2; exit 1; }
