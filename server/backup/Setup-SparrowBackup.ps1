# One-time setup of the Sparrow server backup from a Windows PC. Started by Setup-SparrowBackup.cmd (double-click).
# Asks for the VPS address, creates an SSH key for this PC if there is none, installs the nightly backup on the
# VPS (the VPS root password is asked once, by ssh itself) and registers the daily copy to this PC.
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName Microsoft.VisualBasic

$server = [Microsoft.VisualBasic.Interaction]::InputBox(
    "Address of your VPS (IP address or name), as you use it for SSH:", "Sparrow backup setup", "").Trim()
if (-not $server) { Write-Host "Cancelled."; exit 1 }

# 1. SSH key of this PC, without passphrase, only if there is none yet.
$sshFolder = Join-Path $HOME ".ssh"
$key = Join-Path $sshFolder "id_ed25519"
if (-not (Test-Path $key)) {
    New-Item -ItemType Directory -Force -Path $sshFolder | Out-Null
    & ssh-keygen -q -t ed25519 -N '""' -f $key
    if ($LASTEXITCODE -ne 0) { throw "ssh-keygen failed" }
}
$publicKey = (Get-Content "$key.pub" -Raw).Trim()

# 2. On the VPS, in one connection: allow the key, install the backup script, run it every night and once now.
# The same script as backup-sparrow.sh next to this file, with Unix line endings.
$backupScript = (Get-Content (Join-Path $PSScriptRoot "backup-sparrow.sh") -Raw) -replace "`r`n", "`n"
$remote = "mkdir -p ~/.ssh && chmod 700 ~/.ssh && touch ~/.ssh/authorized_keys && " +
    "(grep -qxF '$publicKey' ~/.ssh/authorized_keys || echo '$publicKey' >> ~/.ssh/authorized_keys) && " +
    "tr -d '\r' > /root/backup-sparrow.sh && chmod 700 /root/backup-sparrow.sh && " +
    "((crontab -l 2>/dev/null | grep -v backup-sparrow.sh); echo '17 3 * * * /root/backup-sparrow.sh') | crontab - && " +
    "/root/backup-sparrow.sh && ls /root/backups"
Write-Host "Connecting to $server. If asked, enter the VPS root password (only this once)."
$backupScript | & ssh -o StrictHostKeyChecking=accept-new "root@$server" $remote
if ($LASTEXITCODE -ne 0) { throw "Setting up the backup on the VPS failed" }

# 3. Daily copy to this PC.
& (Join-Path $PSScriptRoot "Register-SparrowBackupTask.ps1") -Server $server
Write-Host ""
Write-Host "Done. Backups are copied every day to $(Join-Path $HOME 'Sparrow-backups')."
