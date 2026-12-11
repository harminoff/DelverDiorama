# Builds Delver Diorama's code: java-src\ compiled into mod\DelverDiorama\java\ as Java 8 bytecode, with main.txt (the
# class a code mod loader starts).
#
# Delver ships its own Java 8 with no compiler, so the classes are committed with the mod. The game runs them
# only where a code mod loader is installed in delver.jar (the Delver HD app and the Doom Delver importer both
# install one); otherwise the folder is ignored and the game plays as it always does.
param(
    [string]$GameDir = "C:\Program Files (x86)\Steam\steamapps\common\Delver",
    [string]$ModName = "DelverDiorama"
)
$ErrorActionPreference = 'Stop'

$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$src = Join-Path $root 'java-src'
$out = Join-Path $root "mod\$ModName\java"
$jar = Join-Path $GameDir 'delver.jar'
# Compiled against the game's own jar where a loader has kept it (a loader's jar only adds classes anyway).
$original = Join-Path $GameDir 'delver.jar.original'
if (Test-Path -LiteralPath $original) { $jar = $original }
if (-not (Test-Path -LiteralPath $jar)) { throw "delver.jar not found in $GameDir (pass -GameDir)" }

$files = @(Get-ChildItem $src -Recurse -Filter *.java | Sort-Object FullName | ForEach-Object { $_.FullName })
if ($files.Count -eq 0) { throw "No .java files under $src" }

$fresh = Join-Path $root "build\java"
if (Test-Path $fresh) { Remove-Item -Recurse -Force $fresh }
New-Item -ItemType Directory -Force $fresh | Out-Null
& javac -Xlint:-options --release 8 -encoding UTF-8 -cp $jar -d $fresh @files
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force $out | Out-Null
Copy-Item -Recurse -Force (Join-Path $fresh '*') $out
$main = "# Classes a code mod loader starts when the game loads this mod, one a line (see java-src).`ndelver2d.Main`n"
[IO.File]::WriteAllText((Join-Path $out 'main.txt'), $main, (New-Object Text.UTF8Encoding $false))
"Compiled $($files.Count) file(s) into $out"
