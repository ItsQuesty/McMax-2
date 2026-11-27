$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$libDir = Join-Path $projectRoot 'libs'
[void](New-Item -ItemType Directory -Path $libDir -Force)
$lock = Get-Content -Raw -LiteralPath (Join-Path $projectRoot 'pack/modrinth.index.json') | ConvertFrom-Json
foreach ($entry in $lock.files) {
    $name = [IO.Path]::GetFileName($entry.path)
    if ($name -like 'fabric-api-*') { continue } # Loom resolves Fabric API itself.
    $target = Join-Path $libDir $name
    $expected = $entry.hashes.sha512
    if ((Test-Path -LiteralPath $target) -and (Get-FileHash -LiteralPath $target -Algorithm SHA512).Hash -eq $expected) { continue }
    $part = Join-Path $libDir ([IO.Path]::GetRandomFileName())
    try {
        Invoke-WebRequest -UseBasicParsing -Uri $entry.downloads[0] -OutFile $part
        if ((Get-FileHash -LiteralPath $part -Algorithm SHA512).Hash -ne $expected) { throw "Release checksum mismatch for $name" }
        [IO.File]::Copy($part,$target,$true)
        Write-Output "Verified $name"
    } finally {
        if (Test-Path -LiteralPath $part) { Remove-Item -LiteralPath $part }
    }
}
