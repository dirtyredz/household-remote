<#
.SYNOPSIS
  Runner job-started hook: waits for spare capacity on ANU, then lowers the job to BelowNormal priority.
.DESCRIPTION
  ANU is shared (owner rule 2026-10-23): a job may start only with >= 8 GB free RAM, CPU load < 50 % and at
  most one other Runner.Worker active, checked just before starting. This hook polls every 30 s until all
  three hold, or fails the job after 90 minutes (GitHub gives hooks no timeout of their own). It never
  sends the job elsewhere. Then it sets this job's Runner.Worker to BelowNormal so every step inherits it.
  Status goes to the job console only. Exit codes: 0 = capacity available, 1 = gave up waiting.
#>
$ErrorActionPreference = 'Stop'
$minFreeMb = 8192
$maxCpu = 50
$maxOtherWorkers = 1
$waitLimitMin = 90

function Write-HookLog([string]$m) { Write-Host "job-started: $m" }

# This job's own Runner.Worker: the nearest ancestor of the hook process.
function Get-OwnWorkerId {
  $procId = $PID
  for ($i = 0; $i -lt 8; $i++) {
    $p = Get-CimInstance Win32_Process -Filter "ProcessId=$procId"
    if (-not $p) { return 0 }
    if ($p.Name -eq 'Runner.Worker.exe') { return [int]$p.ProcessId }
    $procId = $p.ParentProcessId
  }
  0
}

$ownWorker = Get-OwnWorkerId

function Get-Capacity {
  $os = Get-CimInstance Win32_OperatingSystem
  $cpu = [int](Get-CimInstance Win32_Processor | Measure-Object LoadPercentage -Average).Average
  $others = @(Get-Process -Name 'Runner.Worker' -ErrorAction SilentlyContinue | Where-Object { $_.Id -ne $ownWorker }).Count
  [pscustomobject]@{ FreeMb = [int]($os.FreePhysicalMemory / 1024); Cpu = $cpu; Workers = $others }
}

$deadline = (Get-Date).AddMinutes($waitLimitMin)
while ($true) {
  $c = Get-Capacity
  $reading = "free=$($c.FreeMb)MB cpu=$($c.Cpu)% otherWorkers=$($c.Workers)"
  if ($c.FreeMb -ge $minFreeMb -and $c.Cpu -lt $maxCpu -and $c.Workers -le $maxOtherWorkers) { Write-HookLog "go: $reading"; break }
  if ((Get-Date) -gt $deadline) {
    Write-HookLog "gave up after $waitLimitMin min: $reading"
    Write-Host "ANU has no spare capacity; re-run the job later."
    exit 1
  }
  Write-HookLog "waiting: $reading"
  Start-Sleep -Seconds 30
}

if ($ownWorker) {
  try {
    (Get-Process -Id $ownWorker).PriorityClass = 'BelowNormal'
    Write-HookLog "Runner.Worker $ownWorker set to BelowNormal"
  } catch { Write-HookLog "could not lower Runner.Worker $ownWorker priority: $($_.Exception.Message)" }
} else { Write-HookLog 'own Runner.Worker not found; priority unchanged' }
exit 0
