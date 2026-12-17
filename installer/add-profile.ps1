param([string]$McDir, [string]$Root)
$ErrorActionPreference = 'Stop'
$path = Join-Path $McDir 'launcher_profiles.json'
Copy-Item $path "$path.before-vibeclient" -Force
$json = [IO.File]::ReadAllText($path) | ConvertFrom-Json
if (-not $json.profiles) { $json | Add-Member -NotePropertyName profiles -NotePropertyValue ([pscustomobject]@{}) -Force }
$now = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ss.fffZ')
foreach ($v in '1.20','1.20.1','1.20.2','1.20.3','1.20.4','1.20.5','1.20.6','1.21','1.21.1','1.21.2','1.21.3','1.21.4','1.21.5','1.21.6','1.21.7','1.21.8','1.21.9','1.21.10','1.21.11') {
    # 1.21.1 keeps the original key and folder so existing worlds and settings stay put.
    if ($v -eq '1.21.1') { $key = 'vibeclient'; $dir = $Root } else { $key = "vibeclient-$v"; $dir = Join-Path $Root "versions\$v" }
    $p = [pscustomobject]@{
        name = "VIBECLIENT $v"; type = 'custom'; icon = 'Grass'
        created = $now; lastUsed = $now
        lastVersionId = "fabric-loader-0.17.3-$v"; gameDir = $dir
    }
    $json.profiles | Add-Member -NotePropertyName $key -NotePropertyValue $p -Force
}
[IO.File]::WriteAllText($path, ($json | ConvertTo-Json -Depth 32), (New-Object Text.UTF8Encoding $false))
