param([string]$McDir, [string]$Root)
$ErrorActionPreference = 'Stop'
$path = Join-Path $McDir 'launcher_profiles.json'
Copy-Item $path "$path.before-vibehack" -Force
$json = [IO.File]::ReadAllText($path) | ConvertFrom-Json
if (-not $json.profiles) { $json | Add-Member -NotePropertyName profiles -NotePropertyValue ([pscustomobject]@{}) -Force }
$now = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ss.fffZ')
foreach ($v in '1.21.1') {
    # 1.21.1 keeps the original key and folder so existing worlds and settings stay put.
    if ($v -eq '1.21.1') { $key = 'vibehack'; $dir = $Root } else { $key = "vibehack-$v"; $dir = Join-Path $Root "versions\$v" }
    $p = [pscustomobject]@{
        name = "VIBEHACK $v"; type = 'custom'; icon = 'Grass'
        created = $now; lastUsed = $now
        lastVersionId = "fabric-loader-0.17.3-$v"; gameDir = $dir
    }
    $json.profiles | Add-Member -NotePropertyName $key -NotePropertyValue $p -Force
}
[IO.File]::WriteAllText($path, ($json | ConvertTo-Json -Depth 32), (New-Object Text.UTF8Encoding $false))
