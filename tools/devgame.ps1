# Starts (or restarts) a private copy of Delver with this mod and its dev tools on, for trying the mod without
# touching the installed game or its saves. The copy lives in -Dir; make it once with -Setup, which copies
# delver.jar (with its code mod loader), the game's Java and the save folder there, and links the mod in. The game's
# steam_appid.txt is left out, so that Steam takes no notice of the copy. Give each copy a port of its own.
#
#   .\tools\devgame.ps1 -Dir D:\scratch\delver-dev -Setup
#   .\tools\devgame.ps1 -Dir D:\scratch\delver-dev            # build, restart, wait for the dev tools
#   Invoke-WebRequest http://127.0.0.1:47833/state            # see java-src\delver2d\Dev.java for the rest
param(
    [Parameter(Mandatory = $true)][string]$Dir,
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver",
    [switch]$Setup,
    [switch]$Stop,
    [switch]$NoBuild,
    [int]$Slot = -1,
    [int]$Port = 47833
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path

if ($Setup) {
    New-Item -ItemType Directory -Force $Dir, (Join-Path $Dir 'mods') | Out-Null
    Copy-Item (Join-Path $GameDir 'delver.jar') $Dir -Force
    # The loader's backup of the game's own jar: the Delver HD launcher will not start the game without it.
    $original = Join-Path $GameDir 'delver.jar.original'
    if (Test-Path -LiteralPath $original) { Copy-Item $original $Dir -Force }
    robocopy (Join-Path $GameDir 'jre-x64-windows') (Join-Path $Dir 'jre-x64-windows') /E /NFL /NDL /NJH /NJS | Out-Null
    robocopy (Join-Path $GameDir 'save') (Join-Path $Dir 'save') /E /NFL /NDL /NJH /NJS | Out-Null
    $link = Join-Path $Dir 'mods\DelverDiorama'
    if (-not (Test-Path $link)) { cmd /c mklink /J "$link" "$(Join-Path $root 'mod\DelverDiorama')" | Out-Null }
    Set-Content (Join-Path $Dir 'save\modslist.dat') '{"modsEnabled": {"mods/DelverDiorama": true}}' -Encoding ascii
    Set-Content (Join-Path $Dir 'save\options.txt') '{"fxaaEnabled": true,"key_attack": -1,"key_jump": 62,"enablePostProcessing": true}' -Encoding ascii
}

$full = (Resolve-Path $Dir).Path
Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -like "*$full*" } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
if ($Stop) { return }
if (-not $NoBuild) { & (Join-Path $PSScriptRoot 'build-java.ps1') -GameDir $GameDir }

$env:DELVER2D_DEV = '1'
$env:DELVER2D_DEV_PORT = "$Port"
Start-Process -FilePath (Join-Path $full 'jre-x64-windows\bin\java.exe') -ArgumentList '-Xmx884m', '-jar', ('"' + (Join-Path $full 'delver.jar') + '"') -WorkingDirectory $full `
    -RedirectStandardOutput (Join-Path $full 'out.log') -RedirectStandardError (Join-Path $full 'err.log')
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Milliseconds 500
    try { $state = (Invoke-WebRequest "http://127.0.0.1:$Port/state" -UseBasicParsing -TimeoutSec 2).Content; break } catch { }
}
if (-not $state) { throw "The dev tools did not answer; see $full\out.log" }
if ($Slot -ge 0) {
    Start-Sleep 2
    (Invoke-WebRequest "http://127.0.0.1:$Port/continue?slot=$Slot" -UseBasicParsing).Content
    Start-Sleep 6
    $state = (Invoke-WebRequest "http://127.0.0.1:$Port/state" -UseBasicParsing).Content
}
$state
