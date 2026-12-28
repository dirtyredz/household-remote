<#
.SYNOPSIS
Verify a successful CI release, sign locally using 1Password, publish public assets last.
.DESCRIPTION
Attended fallback; normal signing is the vault profile "household-remote". Requires installed gh, op, Node, Java and Android build tools 35.0.0.
Before reading any secret, requires HEAD to equal the local tag and a clean worktree.
Dry run does not access 1Password or GitHub. Exit 0 success/dry-run, 1 failure.
#>
[CmdletBinding()]
param([switch]$DryRun, [string]$Tag, [string]$RunId, [string]$KeyDocument, [string]$PasswordReference, [string]$Vault = 'Agents', [string]$AndroidSdk = $env:ANDROID_HOME)
Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '../owner/owner-run.ps1')
Initialize-OwnerRun 'sign-and-publish'
$key = $null
try {
    if ($DryRun) { Write-Log 'DRY RUN: verify CI run/tag/artifact provenance; retrieve key; sign both APK/AAB flavors; verify signer/packages/bytes; replace unsigned assets in the verified draft; download/compare; publish last.'; Complete-OwnerRun 0 }
    if ($Tag -notmatch '^v\d+\.\d+\.\d+$' -or $RunId -notmatch '^\d+$' -or -not $KeyDocument -or -not $PasswordReference) { throw 'Provide Tag, RunId, KeyDocument and PasswordReference' }
    foreach ($tool in @('git', 'gh', 'op', 'node', 'keytool', 'jarsigner')) { if (-not (Find-Tool $tool)) { throw "$tool required" } }
    $tagCommit = & git -C $script:RepoRoot rev-parse --verify --quiet "refs/tags/$Tag^{commit}"
    if ($LASTEXITCODE -ne 0) { throw "Tag $Tag not found locally; fetch it first" }
    $head = & git -C $script:RepoRoot rev-parse HEAD
    if ($LASTEXITCODE -ne 0) { throw 'Cannot read HEAD' }
    if ($head -ne $tagCommit) { throw "HEAD is not the $Tag commit; check out the tag before signing" }
    $dirty = @(& git -C $script:RepoRoot status --porcelain --untracked-files=all)
    if ($LASTEXITCODE -ne 0) { throw 'Cannot read worktree status' }
    if ($dirty.Count) { throw "Worktree is not clean: $($dirty -join '; ')" }
    $key = Join-Path $script:RepoRoot ('.tmp/attended-' + [guid]::NewGuid() + '.p12')
    $password = & op read $PasswordReference
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($password)) { throw 'Cannot read signing password; the 1Password approval may have timed out. Rerun and approve the prompt.' }
    $env:HOUSEHOLD_SIGN_PASSWORD = ([string]$password).Trim()
    Add-LogSecret $env:HOUSEHOLD_SIGN_PASSWORD
    & op document get $KeyDocument --vault $Vault --out-file $key
    if ($LASTEXITCODE -ne 0) { throw 'Cannot retrieve signing document' }
    $env:HOUSEHOLD_KEY_FILE = $key
    if (-not $AndroidSdk) { $AndroidSdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
    $env:ANDROID_HOME = $AndroidSdk
    $code = Invoke-Native (Find-Tool 'node') @((Join-Path $script:RepoRoot 'src/android/releases/publish.mjs'), $Tag, $RunId)
    if ($code -ne 0) { throw 'Release verification/signing/publication failed; inspect log; any public draft remains unpublished' }
} catch { if ($key -and (Test-Path -LiteralPath $key)) { Remove-Item -LiteralPath $key -Force }; $env:HOUSEHOLD_SIGN_PASSWORD = $null; $env:HOUSEHOLD_KEY_FILE = $null; Complete-OwnerRun 1 $_.Exception.Message }
finally { if ($key -and (Test-Path -LiteralPath $key)) { Remove-Item -LiteralPath $key -Force }; $env:HOUSEHOLD_SIGN_PASSWORD = $null; $env:HOUSEHOLD_KEY_FILE = $null }
Complete-OwnerRun 0
