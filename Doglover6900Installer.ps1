& {
$ErrorActionPreference = 'Stop'
$McVersion = '26.2'
# $true = also install Simple Voice Chat; $false = no Voice Chat (an old copy is moved to the backup folder).
$WithVoiceChat = $true
# Direct link to the Doglover Client jar (latest GitHub release). Leave empty to use a jar you already have.
$SpectreUrl = 'https://github.com/doglover6900/doglover-client/releases/latest/download/doglover-client.jar'
$SpectreFile = 'doglover-client-0.9.24+mc26.2.jar'
$Mc = Join-Path $env:APPDATA '.minecraft'
$Mods = Join-Path $Mc 'mods'
$Stage = Join-Path $Mods '.installer_tmp'
$UA = 'Doglover6900Installer/1.1'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

Write-Host ''
Write-Host '== Doglover Client installer (updated by doglover6900) ==' -ForegroundColor Cyan
Write-Host "Doglover Client 0.9.24 | Minecraft $McVersion | Fabric"
Write-Host ''
Write-Host 'This will:'
Write-Host "  - set up Fabric for Minecraft $McVersion and add a 'Doglover Client' profile to the Minecraft Launcher"
if ($WithVoiceChat) { Write-Host "  - download Doglover Client, Fabric API and Simple Voice Chat into: $Mods" }
else { Write-Host "  - download Doglover Client and Fabric API (no Voice Chat) into: $Mods" }
Write-Host '  - move older copies of these mods into a backup folder'
$ans = Read-Host 'Allow this installer to make changes to your Minecraft folder? (y/n)'
if ($ans -notmatch '^(y|yes)$') { Write-Host 'Cancelled. Nothing was changed.'; return }

try {
  New-Item -ItemType Directory -Force -Path $Mods | Out-Null
  if (Test-Path $Stage) { Remove-Item -Recurse -Force $Stage }
  New-Item -ItemType Directory -Force -Path $Stage | Out-Null
  $ProgressPreference = 'SilentlyContinue'
  $staged = @()

  Write-Host "Getting Fabric for Minecraft $McVersion"
  # Assign first, then wrap: Windows PowerShell 5.1 returns a JSON array as one object otherwise.
  $loaders = Invoke-RestMethod -Uri "https://meta.fabricmc.net/v2/versions/loader/$McVersion" -Headers @{ 'User-Agent' = $UA }
  $loaders = @($loaders)
  if ($loaders.Count -eq 0) { throw "Fabric has no loader for Minecraft $McVersion yet." }
  $pick = $loaders | Where-Object { $_.loader.stable } | Select-Object -First 1
  if (-not $pick) { $pick = $loaders[0] }
  $wc = New-Object Net.WebClient; $wc.Headers.Add('User-Agent', $UA); $wc.Encoding = [Text.Encoding]::UTF8
  $fabricJson = $wc.DownloadString("https://meta.fabricmc.net/v2/versions/loader/$McVersion/$($pick.loader.version)/profile/json")
  $fabricId = ($fabricJson | ConvertFrom-Json).id
  Write-Host "  OK $fabricId" -ForegroundColor Green

  $projects = @( @{ Label = 'Fabric API'; Slug = 'fabric-api'; Want = '0.160.0' } )
  if ($WithVoiceChat) { $projects += @{ Label = 'Simple Voice Chat'; Slug = 'simple-voice-chat'; Want = '2.6.24' } }
  foreach ($p in $projects) {
    Write-Host ("Downloading {0} {1}" -f $p.Label, $p.Want)
    $url = "https://api.modrinth.com/v2/project/$($p.Slug)/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22$McVersion%22%5D"
    $versions = Invoke-RestMethod -Uri $url -Headers @{ 'User-Agent' = $UA }
    $versions = @($versions)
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

  $utf8 = New-Object Text.UTF8Encoding $false
  $vdir = Join-Path $Mc "versions\$fabricId"
  New-Item -ItemType Directory -Force -Path $vdir | Out-Null
  [IO.File]::WriteAllText((Join-Path $vdir "$fabricId.json"), $fabricJson, $utf8)
  $now = (Get-Date).ToUniversalTime().ToString("yyyy-MM-dd'T'HH:mm:ss.000'Z'")
  $profileFiles = @('launcher_profiles.json', 'launcher_profiles_microsoft_store.json') | ForEach-Object { Join-Path $Mc $_ } | Where-Object { Test-Path $_ }
  if (-not $profileFiles) { $profileFiles = @(Join-Path $Mc 'launcher_profiles.json') }
  foreach ($pf in $profileFiles) {
    if (Test-Path $pf) {
      Copy-Item $pf "$pf.before-doglover.bak" -Force
      $data = [IO.File]::ReadAllText($pf, $utf8) | ConvertFrom-Json
    } else {
      $data = [pscustomobject]@{ profiles = [pscustomobject]@{}; version = 3 }
    }
    if (-not $data.profiles) { $data | Add-Member -NotePropertyName profiles -NotePropertyValue ([pscustomobject]@{}) -Force }
    $entry = [pscustomobject]@{ name = 'Doglover Client'; type = 'custom'; created = $now; lastUsed = $now; lastVersionId = $fabricId; icon = 'Dirt' }
    $data.profiles | Add-Member -NotePropertyName 'doglover-client' -NotePropertyValue $entry -Force
    [IO.File]::WriteAllText($pf, ($data | ConvertTo-Json -Depth 32), $utf8)
  }

  Write-Host ''
  Write-Host 'Done!' -ForegroundColor Cyan
  Write-Host "Open the Minecraft Launcher, pick 'Doglover Client' in the list next to the Play button, and press Play."
  Write-Host 'If the launcher was already open, close it and open it again so the new profile shows up.'
} catch {
  Write-Host ''
  Write-Host "Install failed: $($_.Exception.Message)" -ForegroundColor Red
  Write-Host 'Nothing in your mods folder was replaced.'
} finally {
  if (Test-Path $Stage) { Remove-Item -Recurse -Force $Stage }
}
}
