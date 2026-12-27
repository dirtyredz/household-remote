<#
.SYNOPSIS
Guards, log export and deletion for one validation run dir under <drive>:\household-remote-ci.
.DESCRIPTION
Defines functions only. remove-run.ps1 sends this file to the build host and calls Invoke-RunDir;
-Root exists for local tests and is never passed by remove-run.ps1. ASCII only (piped over ssh).
#>
$ErrorActionPreference = 'Stop'
$script:ReservedNames = @('repos', 'work', 'cache', 'logs', 'tmp')

function Test-ReparsePoint($Item) { return [bool]($Item.Attributes -band [IO.FileAttributes]::ReparsePoint) }

function Find-RunRoot {
    # E: is protected on ANU: it is not even probed.
    $roots = @(Get-PSDrive -PSProvider FileSystem | Where-Object { $_.Name.Length -eq 1 -and $_.Name -ne 'E' } |
        ForEach-Object { "$($_.Name):\household-remote-ci" } | Where-Object { Test-Path -LiteralPath $_ })
    if ($roots.Count -ne 1) { throw "expected one <drive>:\household-remote-ci, found $($roots.Count)" }
    return $roots[0]
}

function Resolve-RunDir([string]$Root, [string]$Name) {
    # A leading letter or digit and no trailing dot: rules out separators, '..', 8.3 names and 'repos.'.
    if ($Name -notmatch '^[A-Za-z0-9]([A-Za-z0-9._-]*[A-Za-z0-9_-])?$') { throw "refusing name '$Name': not a single plain directory name" }
    if ($script:ReservedNames -contains $Name) { throw "refusing reserved directory '$Name'" }
    $path = Join-Path $Root $Name
    if (-not (Test-Path -LiteralPath $path -PathType Container)) { throw "no run directory $path" }
    if (Test-ReparsePoint (Get-Item -LiteralPath $path -Force)) { throw "refusing ${path}: it is a reparse point" }
    return $path
}

function Assert-RunDirIdle([string]$Path) {
    $pattern = [regex]::Escape($Path) + '(?=$|[\\"''\s;,])'
    foreach ($process in (Get-CimInstance Win32_Process)) {
        $line = "$($process.CommandLine) $($process.ExecutablePath)" -replace '/', '\' -replace '\\{2,}', '\'
        if ($line -match $pattern) { throw "refusing ${Path}: process $($process.ProcessId) ($($process.Name)) references it" }
    }
}

# Every file below $Path; junctions and links are neither listed nor entered.
function Get-RunFiles([string]$Path) {
    foreach ($item in (Get-ChildItem -LiteralPath $Path -Force)) {
        if (Test-ReparsePoint $item) { continue }
        if ($item.PSIsContainer) { Get-RunFiles $item.FullName } else { $item }
    }
}

function Read-Tail([string]$File, [long]$Limit) {
    $stream = [IO.File]::Open($File, 'Open', 'Read', 'ReadWrite')
    try {
        $count = [Math]::Min($stream.Length, $Limit)
        [void]$stream.Seek(-$count, 'End')
        $bytes = New-Object byte[] $count
        $read = 0
        while ($read -lt $count) {
            $got = $stream.Read($bytes, $read, $count - $read)
            if ($got -eq 0) { throw "short read of $File" }
            $read += $got
        }
        return , $bytes
    } finally { $stream.Dispose() }
}

<#
Output lines:  SIZE <bytes> <files>
               LOG <file bytes> <copied bytes> <relative path> [<base64 tail, Inspect without -ListOnly>]
               REMOVED
#>
function Invoke-RunDir {
    param([ValidateSet('Inspect', 'Remove')][string]$Action, [string]$Name, [switch]$ListOnly,
        [string]$Root, [long]$FileLimit = 200KB, [long]$TotalLimit = 2MB)
    if (-not $Root) { $Root = Find-RunRoot }
    $path = Resolve-RunDir $Root $Name
    Assert-RunDirIdle $path
    if ($Action -eq 'Remove') {
        & cmd.exe /c "rmdir /s /q `"$path`""
        if (Test-Path -LiteralPath $path) { throw "$path is still there after rmdir" }
        'REMOVED'
        return
    }
    $files = @(Get-RunFiles $path)
    'SIZE {0} {1}' -f [long]($files | Measure-Object Length -Sum).Sum, $files.Count
    $left = $TotalLimit
    # Newest first, so the total cap drops the oldest logs.
    foreach ($log in ($files | Where-Object { $_.Extension -eq '.log' } | Sort-Object LastWriteTimeUtc -Descending)) {
        $take = [Math]::Min([Math]::Min($log.Length, $FileLimit), $left)
        $left -= $take
        $line = 'LOG {0} {1} {2}' -f $log.Length, $take, $log.FullName.Substring($path.Length + 1).Replace(' ', '%20')
        if (-not $ListOnly -and $take -gt 0) { $line += ' ' + [Convert]::ToBase64String((Read-Tail $log.FullName $take)) }
        $line
    }
}
