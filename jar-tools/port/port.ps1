# Builds the Minecraft 26.3 jar from the 26.2 Doglover jar and checks every Minecraft reference.
# Usage: .\jar-tools\port\port.ps1 -Jar <doglover 26.2 jar> -FabricApi <fabric-api 26.3 jar> [-Check]  (writes build\doglover-client-0.9.24+mc26.3.jar)
# Steps: Remap (renamed classes, mc26.3.map) -> compile compat/ against 26.3 -> Fix (mc26.3.fixes,
# adds compat classes + mixin config) -> optional RefCheck against 26.3 + Fabric API.
param([Parameter(Mandatory)][string]$Jar, [Parameter(Mandatory)][string]$FabricApi, [switch]$Check)
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
# JDK 25+: JAVA_HOME if set, else the javac on PATH.
if ($env:JAVA_HOME) { $jdk = Join-Path $env:JAVA_HOME 'bin' }
elseif (Test-Path "$env:USERPROFILE\.jdks\temurin-26.0.2.1\bin") { $jdk = "$env:USERPROFILE\.jdks\temurin-26.0.2.1\bin" }
else { $jdk = Split-Path -Parent (Get-Command javac -ErrorAction Stop).Source }
$L = "$env:APPDATA\.minecraft\libraries"
$asmDir = "$L\org\ow2\asm"
$cp = (@('asm','asm-tree','asm-commons','asm-analysis','asm-util') | ForEach-Object { "$asmDir\$_\9.10.1\$_-9.10.1.jar" }) -join ';'
$work = Join-Path $env:TEMP 'doglover-port'
New-Item -ItemType Directory "$work\classes" -Force | Out-Null

& "$jdk\javac.exe" -nowarn -cp $cp -d "$work\classes" "$here\Remap.java" "$here\RefCheck.java" "$here\Fix.java" "$here\Uses.java" "$here\AtCheck.java"
if ($LASTEXITCODE) { throw 'javac failed' }

# Minecraft 26.3 + its libraries + Fabric + the jar's nested libraries (imgui) for compiling compat/
$j = Get-Content "$env:APPDATA\.minecraft\versions\26.3\26.3.json" -Raw | ConvertFrom-Json
$envJars = @("$env:APPDATA\.minecraft\versions\26.3\26.3.jar")
foreach ($x in $j.libraries) { if ($x.downloads.artifact.path -and (Test-Path "$L\$($x.downloads.artifact.path)")) { $envJars += "$L\$($x.downloads.artifact.path)" } }
$nested = "$work\nested"; Remove-Item $nested -Recurse -Force -ErrorAction SilentlyContinue; New-Item -ItemType Directory $nested | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
$z = [IO.Compression.ZipFile]::OpenRead((Resolve-Path $Jar).Path)
foreach ($e in $z.Entries) { if ($e.FullName -like 'META-INF/jars/*.jar') { [IO.Compression.ZipFileExtensions]::ExtractToFile($e, "$nested\$($e.Name)", $true) } }
$z.Dispose()
# MixinExtras (WrapOperation, @Local) ships inside Fabric Loader
$z = [IO.Compression.ZipFile]::OpenRead((Get-ChildItem "$L\net\fabricmc\fabric-loader" -Recurse -Filter 'fabric-loader-*.jar' | Sort-Object FullName | Select-Object -Last 1).FullName)
foreach ($e in $z.Entries) { if ($e.FullName -like 'META-INF/jars/mixinextras*.jar') { [IO.Compression.ZipFileExtensions]::ExtractToFile($e, "$nested\$($e.Name)", $true) } }
$z.Dispose()
# compat/ also sees the client's own classes (renamed for 26.3), so it can call the modules
& "$jdk\java.exe" -cp "$work\classes;$cp" Remap $Jar "$work\remapped.jar" "$here\mc26.3.map"
if ($LASTEXITCODE) { throw 'remap failed' }
$compileCp = ($envJars + (Get-ChildItem "$L\net\fabricmc" -Recurse -Filter *.jar | ForEach-Object FullName) + (Get-ChildItem $nested -Filter *.jar | ForEach-Object FullName) + $FabricApi + "$work\remapped.jar") -join ';'
Remove-Item "$work\compat" -Recurse -Force -ErrorAction SilentlyContinue
$src = Get-ChildItem "$here\compat\src" -Recurse -Filter *.java | ForEach-Object FullName
& "$jdk\javac.exe" -nowarn -XDsuppressNotes --release 25 -cp $compileCp -d "$work\compat" @src
if ($LASTEXITCODE) { throw 'compat javac failed' }

New-Item -ItemType Directory build -Force | Out-Null
$out = Join-Path (Resolve-Path build).Path 'doglover-client-0.9.24+mc26.3.jar'
& "$jdk\java.exe" -Xmx2g -cp "$work\classes;$cp;$compileCp" Fix "$work\remapped.jar" $out "$here\mc26.3.fixes" "$work\compat" "$here\compat\resources" @envJars $FabricApi
if ($LASTEXITCODE) { throw 'fix failed' }

if ($Check) {
    & "$jdk\java.exe" -Xmx3g -cp "$work\classes;$cp" RefCheck $out "$work\check263.txt" @envJars "$L\net\fabricmc" $FabricApi
    & "$jdk\java.exe" -cp "$work\classes;$cp" AtCheck $out "$env:APPDATA\.minecraft\versions\26.3\26.3.jar"
}
Write-Host "built $out"
