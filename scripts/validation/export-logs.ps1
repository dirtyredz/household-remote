<#
.SYNOPSIS
Save the log tails reported by Invoke-RunDir -Action Inspect on this machine.
.DESCRIPTION
Defines a function only (dot-sourced by remove-run.ps1 and the tests).
#>

# Writes each LOG line's tail into a new directory under $Archive and returns that directory.
# Nothing is ever overwritten: the directory and every file must not exist yet, else it throws.
function Export-RunLogs([string[]]$Lines, [string]$Archive) {
    New-Item -ItemType Directory -Force -Path $Archive | Out-Null
    $target = Join-Path $Archive ('{0}-{1}' -f (Get-Date -Format 'yyyyMMdd-HHmmss-fff'), $PID)
    New-Item -ItemType Directory -Path $target -ErrorAction Stop | Out-Null
    foreach ($line in @($Lines | Where-Object { $_ -like 'LOG *' })) {
        $null, $null, $take, $relative, $data = $line -split ' '
        if ([long]$take -eq 0) { continue }
        $relative = $relative.Replace('%20', ' ')
        $content = [Convert]::FromBase64String($data)
        if ($content.Length -ne [long]$take) { throw "truncated transfer of $relative" }
        $stream = [IO.File]::Open((Join-Path $target ($relative -replace '[\\/]', '__')), 'CreateNew')
        try { $stream.Write($content, 0, $content.Length) } finally { $stream.Dispose() }
    }
    return $target
}
