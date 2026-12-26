# The Workshop id of Harminoff's Mod Loader, which the mod's page sends players to. It is kept in one place,
# workshop\loader-id.txt, and written {LOADER_ID} everywhere else. For the package and upload scripts.

# The id, or nothing while the file is empty: the loader has not been uploaded yet.
function Get-LoaderId([string]$Root) {
    $file = Join-Path $Root 'workshop\loader-id.txt'
    if (-not (Test-Path -LiteralPath $file)) { throw "$file is missing" }
    $id = [IO.File]::ReadAllText($file).Trim()
    if ($id -and $id -notmatch '^\d{6,20}$') { throw "$file should hold the loader's Workshop id, a number, and nothing else: '$id'" }
    $id
}

# Copies a page's text to a file with the id put in, and sees that nothing is left to fill in.
function Copy-WithLoaderId([string]$From, [string]$To, [string]$Id) {
    $text = [IO.File]::ReadAllText($From).Replace('{LOADER_ID}', $Id)
    if ($text -match '\{[A-Z_]+\}') { throw "$From still has $($Matches[0]) in it" }
    New-Item -ItemType Directory -Force (Split-Path $To) | Out-Null
    [IO.File]::WriteAllText($To, $text, (New-Object Text.UTF8Encoding $false))
}
