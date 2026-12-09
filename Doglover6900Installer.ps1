& {
$ErrorActionPreference = 'Stop'
$McVersion = '26.2'
# Direct link to the Doglover Client jar (latest GitHub release). Leave empty to use a jar you already have.
$SpectreUrl = 'https://github.com/doglover6900/doglover-client/releases/latest/download/doglover-client.jar'
$SpectreFile = 'doglover-client-0.9.24+mc26.2.jar'
$Mods = Join-Path $env:APPDATA '.minecraft\mods'
$Stage = Join-Path $Mods '.installer_tmp'

Write-Host ''
Write-Host '== Doglover Client installer (updated by doglover6900) ==' -ForegroundColor Cyan
Write-Host "Doglover Client 0.9.24 | Minecraft $McVersion | Fabric"
Write-Host ''
Write-Host 'This will download Fabric API and Simple Voice Chat, add Doglover Client,'
Write-Host "and copy all three jars into: $Mods"
Write-Host 'Older copies of these mods are moved into a backup folder.'
$ans = Read-Host 'Allow this installer to make changes to your Minecraft folder? (y/n)'
if ($ans -notmatch '^(y|yes)$') { Write-Host 'Cancelled. Nothing was changed.'; return }

try {
  New-Item -ItemType Directory -Force -Path $Mods | Out-Null
  if (Test-Path $Stage) { Remove-Item -Recurse -Force $Stage }
  New-Item -ItemType Directory -Force -Path $Stage | Out-Null
  $ProgressPreference = 'SilentlyContinue'
  $staged = @()

  $projects = @(
    @{ Label = 'Fabric API'; Slug = 'fabric-api'; Want = '0.160.0' },
    @{ Label = 'Simple Voice Chat'; Slug = 'simple-voice-chat'; Want = '2.6.24' }
  )
  foreach ($p in $projects) {
    Write-Host ("Downloading {0} {1}" -f $p.Label, $p.Want)
    $url = "https://api.modrinth.com/v2/project/$($p.Slug)/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22$McVersion%22%5D"
    $versions = @(Invoke-RestMethod -Uri $url -Headers @{ 'User-Agent' = 'Doglover6900Installer/1.0' })
    if ($versions.Count -eq 0) { throw "No Fabric build for Minecraft $McVersion found for $($p.Label)." }
    $v = $versions | Where-Object { $_.version_number -like "*$($p.Want)*" } | Select-Object -First 1
    if (-not $v) { $v = $versions[0] }
    $f = $v.files | Where-Object { $_.primary } | Select-Object -First 1
    if (-not $f) { $f = $v.files[0] }
    $dest = Join-Path $Stage $f.filename
    Invoke-WebRequest -Uri $f.url -OutFile $dest -UseBasicParsing
    $hash = (Get-FileHash -Algorithm SHA512 $dest).Hash
    if ($hash -ne $f.hashes.sha512.ToUpper()) { throw "Checksum mismatch for $($f.filename)." }
    $staged += $f.filename
    Write-Host "  OK $($f.filename)" -ForegroundColor Green
  }

  Write-Host 'Getting Doglover Client'
  $spectreDest = Join-Path $Stage $SpectreFile
  if ($SpectreUrl) {
    Invoke-WebRequest -Uri $SpectreUrl -OutFile $spectreDest -UseBasicParsing
  } else {
    $found = Get-ChildItem -Path "$env:USERPROFILE\Downloads", "$env:USERPROFILE\Desktop" -Filter 'doglover-client-*.jar' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime | Select-Object -Last 1
    if ($found) { $src = $found.FullName } else { $src = (Read-Host '  Path or link to the client jar').Trim('"') }
    if ($src -match '^https?://') { Invoke-WebRequest -Uri $src -OutFile $spectreDest -UseBasicParsing }
    elseif (Test-Path $src) { Copy-Item $src $spectreDest }
    else { throw 'Could not find the client jar.' }
  }
  $staged += $SpectreFile
  Write-Host "  OK $SpectreFile" -ForegroundColor Green

  $backup = Join-Path $Mods ('_old_' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
  Get-ChildItem -Path $Mods -Filter '*.jar' | Where-Object { $_.Name -match '^(fabric-api-|voicechat-fabric-|spectre-|doglover-client-)' } | ForEach-Object {
    New-Item -ItemType Directory -Force -Path $backup | Out-Null
    Move-Item $_.FullName $backup
  }
  foreach ($n in $staged) { Move-Item (Join-Path $Stage $n) (Join-Path $Mods $n) -Force }

  Write-Host ''
  Write-Host "Done. Installed to $Mods" -ForegroundColor Cyan
  Write-Host "Launch the Fabric $McVersion profile in the Minecraft launcher."
  Write-Host "If you have no Fabric profile yet, get Fabric Loader 0.19.3 or newer from https://fabricmc.net/use/installer/"
} catch {
  Write-Host ''
  Write-Host "Install failed: $($_.Exception.Message)" -ForegroundColor Red
  Write-Host 'Nothing in your mods folder was replaced.'
} finally {
  if (Test-Path $Stage) { Remove-Item -Recurse -Force $Stage }
}
}
