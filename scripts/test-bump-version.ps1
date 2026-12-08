$ErrorActionPreference = 'Stop'

$script = Join-Path $PSScriptRoot 'bump-version.ps1'
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ("bump-test-" + [guid]::NewGuid().ToString('N'))
$null = New-Item -ItemType Directory -Path $temp
$fake = Join-Path $temp 'build.gradle.kts'

try {
    [System.IO.File]::WriteAllText(
        $fake,
        "android {`n    defaultConfig {`n        versionCode = 10100`n        versionName = `"1.1.0`"`n    }`n}`n",
        [System.Text.UTF8Encoding]::new($false)
    )

    & $script -Part patch -GradleFile $fake | Out-Null
    $afterPatch = [System.IO.File]::ReadAllText($fake)
    if ($afterPatch -notmatch 'versionCode = 10101' -or $afterPatch -notmatch 'versionName = "1.1.1"') {
        throw "patch bump gagal"
    }

    & $script -Part minor -GradleFile $fake | Out-Null
    $afterMinor = [System.IO.File]::ReadAllText($fake)
    if ($afterMinor -notmatch 'versionCode = 10200' -or $afterMinor -notmatch 'versionName = "1.2.0"') {
        throw "minor bump gagal"
    }

    & $script -Part major -GradleFile $fake | Out-Null
    $afterMajor = [System.IO.File]::ReadAllText($fake)
    if ($afterMajor -notmatch 'versionCode = 20000' -or $afterMajor -notmatch 'versionName = "2.0.0"') {
        throw "major bump gagal"
    }

    Write-Output 'bump-version.ps1: patch/minor/major OK'
} finally {
    Remove-Item -Recurse -Force -LiteralPath $temp
}
