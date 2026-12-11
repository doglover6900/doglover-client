# Launches Minecraft 26.2 + Fabric offline with the instance at .minecraft\instances\Spectre-26.2-cmp (for testing the port).
# Output goes to <instance>\launch.log. Usage: .\handoff\jar-tools\port\run262.ps1
$ErrorActionPreference = 'Stop'
$mc = "$env:APPDATA\.minecraft"; $L = "$mc\libraries"
$inst = "$mc\instances\Spectre-26.2-cmp"; New-Item -ItemType Directory "$inst\mods" -Force | Out-Null
$java = "$env:USERPROFILE\.jdks\temurin-26.0.2.1\bin\java.exe"
$j = Get-Content "$mc\versions\26.2\26.2.json" -Raw | ConvertFrom-Json
$f = Get-Content "$mc\versions\fabric-loader-0.20.1-26.2\fabric-loader-0.20.1-26.2.json" -Raw | ConvertFrom-Json
function Test-Allowed($lib) {
    if (-not $lib.rules) { return $true }
    $allow = $false
    foreach ($r in $lib.rules) {
        $m = (-not $r.os) -or ($r.os.name -eq 'windows' -and $r.os.arch -ne 'arm64')
        if ($m) { $allow = ($r.action -eq 'allow') }
    }
    return $allow
}
$cp = @()
foreach ($lib in $f.libraries) { $p = $lib.name.Split(':'); $cp += "$L\$($p[0].Replace('.','\'))\$($p[1])\$($p[2])\$($p[1])-$($p[2]).jar" }
$fabricAsm = $cp | ForEach-Object { Split-Path $_ -Leaf }
foreach ($lib in $j.libraries) {
    if (-not $lib.downloads.artifact -or -not (Test-Allowed $lib)) { continue }
    $path = "$L\$($lib.downloads.artifact.path)"
    if ($fabricAsm -contains (Split-Path $path -Leaf)) { continue }
    $cp += $path
}
$cp += "$mc\versions\26.2\26.2.jar"
$nat = "$inst\natives"
$args = @('-Xmx3G', '-Dfrost.autoshot=true','-XX:StackShadowPages=32', '--enable-native-access=ALL-UNNAMED', '--add-exports', 'java.base/jdk.internal.misc=ALL-UNNAMED',
    "-Djava.library.path=$nat\java", "-Djna.tmpdir=$nat\jna", "-Dorg.lwjgl.system.SharedLibraryExtractPath=$nat\lwjgl", "-Dio.netty.native.workdir=$nat\netty",
    '-cp', ($cp -join ';'), $f.mainClass,
    '--username', 'FrostTester', '--version', 'fabric-loader-0.20.1-26.2', '--gameDir', $inst, '--assetsDir', "$mc\assets",
    '--assetIndex', $j.assetIndex.id, '--uuid', '00000000-0000-4000-8000-000000000d06', '--accessToken', '0', '--clientId', '0', '--xuid', '0', '--versionType', 'release')
$p = Start-Process -FilePath $java -ArgumentList ($args | ForEach-Object { if ($_ -match '\s') { '"' + $_ + '"' } else { $_ } }) -WorkingDirectory $inst -RedirectStandardOutput "$inst\launch.log" -RedirectStandardError "$inst\launch.err.log" -PassThru
Write-Host "started pid $($p.Id)"

