<#
.SYNOPSIS
Copy a validation run's logs off ANU/Folkvangr, then delete its run dir.
.DESCRIPTION
Runs from Valhalla over ssh. Deletes only <drive>:\household-remote-ci\<Name> (guards in run-dir.ps1),
after its *.log tails are saved in .tmp/validation-logs/<Name>/. Copy out other results first.
Dry run lists the logs and size and changes nothing on the host. Exit 0 success, 1 failure.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][ValidateSet('anu', 'folkvangr')][string]$HostName,
    [Parameter(Mandatory = $true)][string]$Name,
    [switch]$DryRun
)
Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '../owner/owner-run.ps1')
Initialize-OwnerRun 'remove-run'

function Invoke-OnHost([string]$Call) {
    # The script travels on stdin, so nothing needs quoting through ssh and nothing is left on the host.
    # It is base64 so that a byte-order mark added by the pipe can be stripped.
    $bootstrap = '$ProgressPreference=''SilentlyContinue''; try { $b=[Console]::In.ReadToEnd() -replace ''[^A-Za-z0-9+/=]'',''''; & ([scriptblock]::Create([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($b)))) } catch { "REFUSED $($_.Exception.Message)"; exit 1 }'
    $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($bootstrap))
    $source = (Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'run-dir.ps1')) + "`n$Call`n"
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue' # ssh writes warnings to stderr
    try {
        $payload = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($source))
        $output = @($payload | & ssh -o BatchMode=yes $HostName "powershell -NoProfile -EncodedCommand $encoded")
        $code = $LASTEXITCODE
    } finally { $ErrorActionPreference = $previous }
    if ($code -ne 0) {
        $reason = @($output | Where-Object { $_ -like 'REFUSED *' }) -join '; '
        throw "$HostName exit $code. $reason"
    }
    return $output
}

try {
    # Checked here as well as on the host: the name is embedded in the script sent there.
    if ($Name -notmatch '^[A-Za-z0-9._-]+$') { throw "refusing name '$Name'" }
    $listOnly = if ($DryRun) { ' -ListOnly' } else { '' }
    $lines = @(Invoke-OnHost "Invoke-RunDir -Action Inspect -Name '$Name'$listOnly")
    $size = @($lines | Where-Object { $_ -like 'SIZE *' })
    if ($size.Count -ne 1) { throw "no size report from $HostName" }
    $null, $bytes, $count = $size[0] -split ' '
    Write-Log ('{0} on {1}: {2:N1} MB in {3} files' -f $Name, $HostName, ($bytes / 1MB), $count)
    $target = Join-Path $script:RepoRoot ".tmp/validation-logs/$Name"
    if (-not $DryRun) { New-Item -ItemType Directory -Force -Path $target | Out-Null }
    foreach ($line in @($lines | Where-Object { $_ -like 'LOG *' })) {
        $null, $length, $take, $relative, $data = $line -split ' '
        $relative = $relative.Replace('%20', ' ')
        Write-Log ('log {0}: {1} of {2} bytes' -f $relative, $take, $length)
        if ($DryRun -or [long]$take -eq 0) { continue }
        $content = [Convert]::FromBase64String($data)
        if ($content.Length -ne [long]$take) { throw "truncated transfer of $relative" }
        [IO.File]::WriteAllBytes((Join-Path $target ($relative -replace '[\\/]', '__')), $content)
    }
    if ($DryRun) { Write-Log "DRY RUN: would save those logs to $target and delete the directory." }
    else {
        Write-Log "logs saved to $target"
        if (@(Invoke-OnHost "Invoke-RunDir -Action Remove -Name '$Name'") -notcontains 'REMOVED') { throw 'removal not confirmed' }
        Write-Log "removed $Name from $HostName"
    }
} catch { Complete-OwnerRun 1 $_.Exception.Message }
Complete-OwnerRun 0
