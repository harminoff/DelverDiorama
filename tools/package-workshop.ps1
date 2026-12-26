# Makes the folder to upload to the Steam Workshop: dist\DelverDiorama, a fresh build of the code and a clean copy
# of mod\DelverDiorama; and dist\page: the description and the change notes, with the id of Harminoff's Mod Loader
# (workshop\loader-id.txt) put in. See workshop\UPLOAD.md.
param(
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver",
    [switch]$NoBuild
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$mod = Join-Path $root 'mod\DelverDiorama'
$out = Join-Path $root 'dist\DelverDiorama'
$page = Join-Path $root 'dist\page'
. (Join-Path $PSScriptRoot 'loader-id.ps1')

if (-not $NoBuild) { & (Join-Path $PSScriptRoot 'build-java.ps1') -GameDir $GameDir }
foreach ($needed in 'java\main.txt', 'java\delver2d\Main.class', 'java\delver2d\SettingsWindow.class', 'tools\modtools.json', 'modPreview.png') {
    if (-not (Test-Path -LiteralPath (Join-Path $mod $needed))) { throw "mod\DelverDiorama\$needed is missing" }
}

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force $out | Out-Null
Copy-Item -Recurse -Force (Join-Path $mod '*') $out
# The test tools (a local server for driving the game from scripts) are for development only: players never get them.
Get-ChildItem (Join-Path $out 'java\delver2d') -Filter 'Dev*.class' | Remove-Item -Force
if (Get-ChildItem $out -Recurse -Filter 'Dev*.class') { throw "The test tools are still in the package" }
if (Test-Path (Join-Path $out 'java\harminoff')) { throw "Mod Tools' own classes are in the package: only the loader's item brings them" }
$files = @(Get-ChildItem $out -Recurse -File)
"Packaged $($files.Count) file(s), $([math]::Round(($files | Measure-Object Length -Sum).Sum / 1KB)) KB, into $out"
# Only texts with the id in them are left there to be pasted or uploaded: none while there is no id.
if (Test-Path $page) { Remove-Item -Recurse -Force $page }
$loader = Get-LoaderId $root
if ($loader) {
    foreach ($text in 'description.txt', 'changenotes.txt') {
        Copy-WithLoaderId (Join-Path $root "workshop\$text") (Join-Path $page $text) $loader
    }
    "The page's texts, with the loader's id $loader, are in $page"
} else {
    "NOT READY TO UPLOAD: workshop\loader-id.txt is empty. Put the Workshop id of Harminoff's Mod Loader in it."
}
if (-not (Test-Path (Join-Path $out 'modInfo.json'))) {
    "No modInfo.json yet: DelvEdit writes it into the folder on the first upload. Copy it back to mod\DelverDiorama afterwards."
}
