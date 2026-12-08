param(
    [ValidateSet('patch', 'minor', 'major')]
    [string]$Part = 'patch',
    [switch]$Commit,
    [string]$GradleFile = (Join-Path $PSScriptRoot '..\app\build.gradle.kts')
)

$ErrorActionPreference = 'Stop'

$path = (Resolve-Path -LiteralPath $GradleFile).Path
$text = [System.IO.File]::ReadAllText($path)

if ($text -notmatch 'versionName\s*=\s*"(\d+)\.(\d+)\.(\d+)"') {
    throw "versionName tidak ditemukan di $path"
}
$major = [int]$Matches[1]
$minor = [int]$Matches[2]
$patch = [int]$Matches[3]

switch ($Part) {
    'patch' { $patch++ }
    'minor' { $minor++; $patch = 0 }
    'major' { $major++; $minor = 0; $patch = 0 }
}

$name = "$major.$minor.$patch"
$code = $major * 10000 + $minor * 100 + $patch

if ($text -notmatch 'versionCode\s*=\s*\d+') {
    throw "versionCode tidak ditemukan di $path"
}
$text = [regex]::Replace($text, 'versionCode\s*=\s*\d+', "versionCode = $code")
$text = [regex]::Replace($text, 'versionName\s*=\s*"[^"]+"', "versionName = `"$name`"")
[System.IO.File]::WriteAllText($path, $text, [System.Text.UTF8Encoding]::new($false))

Write-Output "Versi naik ke $name (versionCode $code)"

if ($Commit) {
    git add -- $path
    git commit -m "chore: bump version to $name"
    git tag -a "v$name" -m "Keuangan Kantor v$name"
    Write-Output "Commit dan tag v$name dibuat. Push dengan: git push origin main --tags"
}
