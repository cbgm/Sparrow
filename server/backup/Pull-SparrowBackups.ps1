# Copies the Sparrow server backups from the VPS to this PC and keeps the last 60 days here.
# The VPS creates them every night with /root/backup-sparrow.sh. Needs SSH key login (see README.txt).
param(
    [Parameter(Mandatory = $true)][string]$Server,
    [string]$Target = (Join-Path $HOME "Sparrow-backups"),
    [int]$KeepDays = 60
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $Target | Out-Null
$log = Join-Path $Target "pull.log"

function Write-Log([string]$text) {
    "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')  $text" | Add-Content -Path $log
}

try {
    # BatchMode: never ask for a password; a missing key fails instead of hanging.
    & scp -B -q -o BatchMode=yes -o ConnectTimeout=20 "root@${Server}:/root/backups/*.tar.gz" "$Target\"
    if ($LASTEXITCODE -ne 0) { throw "scp exited with $LASTEXITCODE" }
    Get-ChildItem -Path $Target -Filter *.tar.gz |
        Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$KeepDays) } |
        Remove-Item -Force
    $count = (Get-ChildItem -Path $Target -Filter *.tar.gz).Count
    Write-Log "OK: $count backup files in $Target"
} catch {
    Write-Log "FAILED: $($_.Exception.Message)"
    exit 1
}
