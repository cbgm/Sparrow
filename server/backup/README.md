# Sparrow server backup

Backs up what a Sparrow server cannot recreate: the Directory's signing key and registrations, the phone verifier's
keys, the Control Plane's root identity and every Community Node's identity. Works for Coolify and for the
installer (window or terminal). Databases and attachments are left out; they are large and fill again as apps and
servers register.

| File | Runs on | What it does |
|---|---|---|
| `backup-sparrow.sh` | the server (Linux, as root) | one `.tar.gz` per volume into `/root/backups`, keeps 14 days |
| `restore-sparrow.sh` | the server | puts one archive back into a Docker volume |
| `Setup-SparrowBackup.cmd` | your Windows PC | one-time setup of everything below, by double-click |
| `Setup-SparrowBackup.ps1`, `Register-SparrowBackupTask.ps1`, `Pull-SparrowBackups.ps1` | your Windows PC | used by the setup and the daily task |

## Set up from a Windows PC (recommended)

Double-click `Setup-SparrowBackup.cmd`, paste the server's address and, if ssh asks, enter the server's root
password once. It creates an SSH key for the PC if there is none, installs `backup-sparrow.sh` on the server (every
night at 03:17), and registers the Windows task *Sparrow server backup*, which copies the archives to
`%USERPROFILE%\Sparrow-backups` every day at 10:17 (or as soon as the PC is on) and keeps 60 days. Each copy writes a
line to `pull.log` there. Both run once right away.

## Set up by hand (Linux or macOS)

On the server:

```bash
curl -fsSL https://raw.githubusercontent.com/cbgm/Sparrow/master/server/backup/backup-sparrow.sh -o /root/backup-sparrow.sh
chmod 700 /root/backup-sparrow.sh && /root/backup-sparrow.sh
(crontab -l 2>/dev/null; echo '17 3 * * * /root/backup-sparrow.sh') | crontab -
```

On your computer (with SSH key login to the server), every day:

```bash
(crontab -l 2>/dev/null; echo '17 10 * * * scp -q root@203.0.113.10:/root/backups/*.tar.gz ~/Sparrow-backups/') | crontab -
```

A backup that stays only on the server is lost together with it: always keep a copy elsewhere. The archives contain
the Directory's signing key; keep them private.

## Check that it works

1. **Right after the setup** the window lists the archives on the server, one per volume
   (`<name>_directory-state-<date>.tar.gz`, `…phone-verifier-state…`, `…registry-identity…`, `…node-identity…`).
2. **On the PC** the same files are in `%USERPROFILE%\Sparrow-backups`, and the last line of `pull.log` starts with
   `OK:`.
3. **The next day** `pull.log` has a new line and the folder holds files with that day's date: the nightly backup on
   the server and the daily copy both ran.

## Practise a restore

Practise once on a test or develop installation, never on production:

1. Note the Directory's key: `https://<directory>/.well-known/sparrow-directory`, value `publicKey`.
2. Find its volume and newest archive on the server:

    ```bash
    docker volume ls | grep directory-state
    ls /root/backups | grep directory-state
    ```

3. Stop the Directory (Coolify: **Stop** on the resource; installer: **Stop**), restore and start it again:

    ```bash
    sh restore-sparrow.sh --replace /root/backups/<volume>-<date>.tar.gz <volume>
    ```

4. Check: `https://<directory>/health` answers, `/.well-known/sparrow-directory` shows the **same** `publicKey`,
   `/v1/control-planes` still lists the Control Planes, and an app still connects and signs up a test number.

For a full drill, recover the Directory on a new test server as in
[Recovering the Directory](../../docs/server/installation.md#recovering-the-directory) and switch a debug app to the
new address in Settings → Network.

## Restore

1. Stop the server that uses the volume (Coolify: **Stop** on the resource; installer: **Stop**).
2. Copy the archive to the server and restore it:

    ```bash
    ./restore-sparrow.sh /root/backups/<volume>-<date>.tar.gz <volume>
    ```

    On a new Coolify resource the volume has a new name (`<new-uuid>_directory-state`): deploy the resource once,
    stop it, then restore into its volume with `--replace`.

3. Start the server again.

Restoring the Directory on a new server and with a new domain:
[Installing the servers](../../docs/server/installation.md#recovering-the-directory).
