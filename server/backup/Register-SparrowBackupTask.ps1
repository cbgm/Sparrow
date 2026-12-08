# Registers a daily Windows task that pulls the Sparrow server backups to this PC.
# Run once: powershell -ExecutionPolicy Bypass -File .\Register-SparrowBackupTask.ps1 -Server <vps-ip>
param(
    [Parameter(Mandatory = $true)][string]$Server,
    [string]$Target = (Join-Path $HOME "Sparrow-backups"),
    [string]$At = "10:17"
)

$ErrorActionPreference = "Stop"
$folder = Join-Path $HOME "Sparrow-backup-tools"
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$script = Join-Path $folder "Pull-SparrowBackups.ps1"
Copy-Item -Force -Path (Join-Path $PSScriptRoot "Pull-SparrowBackups.ps1") -Destination $script

$action = New-ScheduledTaskAction -Execute "powershell.exe" `
    -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$script`" -Server $Server -Target `"$Target`""
$trigger = New-ScheduledTaskTrigger -Daily -At $At
# A day the PC was off is caught up as soon as it is on again.
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -RunOnlyIfNetworkAvailable `
    -ExecutionTimeLimit (New-TimeSpan -Minutes 30)
Register-ScheduledTask -TaskName "Sparrow server backup" -Action $action -Trigger $trigger -Settings $settings `
    -Description "Copies the Sparrow server backups from $Server to $Target" -Force | Out-Null

Write-Host "Task 'Sparrow server backup' registered: daily at $At (or as soon as the PC is on)."
Write-Host "Running it once now..."
Start-ScheduledTask -TaskName "Sparrow server backup"
Start-Sleep -Seconds 15
Get-Content (Join-Path $Target "pull.log") -Tail 1
