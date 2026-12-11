# Builds build\tmp.jar from the original Spectre jar. Usage: .\handoff\jar-tools\build.ps1 <original.jar>
param([Parameter(Mandatory)] [string] $Orig)
$ErrorActionPreference = 'Stop'
$jdk = "$env:USERPROFILE\.jdks\temurin-26.0.2.1\bin"
$py = "$env:USERPROFILE\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe"
$tools = $PSScriptRoot; $na = "$tools\newassets"
$work = Join-Path $env:TEMP 'frost-build'; $ox = "$work\orig"
if (-not (Test-Path "$ox\net")) { Add-Type -AssemblyName System.IO.Compression.FileSystem; New-Item -ItemType Directory -Force $ox | Out-Null; [IO.Compression.ZipFile]::ExtractToDirectory($Orig, $ox) }
$lib = "$env:APPDATA\.minecraft\libraries\org\ow2\asm"
$asm = "$lib\asm\9.10.1\asm-9.10.1.jar;$lib\asm-tree\9.10.1\asm-tree-9.10.1.jar;$lib\asm-analysis\9.10.1\asm-analysis-9.10.1.jar"
Remove-Item -Recurse -Force "$work\decor", "$work\patch" -ErrorAction SilentlyContinue
New-Item -ItemType Directory "$work\decor", "$work\patch" | Out-Null
& "$jdk\javac.exe" --release 25 -nowarn -cp "$ox;$ox\META-INF\jars\imgui-java-binding-1.90.0.jar" -d "$work\decor" "$tools\frostui\src\net\spectre\client\gui\FrostDecor.java"; if ($LASTEXITCODE) { throw 'javac FrostDecor failed' }
# Frost Pack and Snow Trail modules: compiled against Minecraft 26.2, Fabric Loader and the Fabric resource loader (taken from fabric-api)
$mc = "$env:APPDATA\.minecraft\versions\26.2\26.2.jar"
$fl = (Get-ChildItem "$env:APPDATA\.minecraft\libraries\net\fabricmc\fabric-loader" -Recurse -Filter 'fabric-loader-*.jar' | Sort-Object Name | Select-Object -Last 1).FullName
$fapi = (Get-ChildItem "$env:APPDATA\.minecraft\instances\Spectre-26.2\mods\fabric-api-*.jar" | Select-Object -First 1).FullName
$rl = "$work\fabric-resource-loader-v1.jar"; $mclibs = ((Get-Content "$env:APPDATA\.minecraft\versions\26.2\26.2.json" -Raw | ConvertFrom-Json).libraries | Where-Object { $_.downloads.artifact } | ForEach-Object { "$env:APPDATA\.minecraft\libraries\$($_.downloads.artifact.path)" } | Where-Object { Test-Path $_ }) -join ';'; Add-Type -AssemblyName System.IO.Compression.FileSystem
$fz = [IO.Compression.ZipFile]::OpenRead($fapi); [IO.Compression.ZipFileExtensions]::ExtractToFile(($fz.Entries | Where-Object FullName -match 'fabric-resource-loader-v1-.*\.jar$'), $rl, $true); $fz.Dispose()
& "$jdk\javac.exe" --release 25 -nowarn -cp "$ox;$mc;$fl;$rl;$mclibs" -d "$work\decor" "$tools\frostui\src\net\spectre\client\module\impl\render\FrostPackModule.java" "$tools\frostui\src\net\spectre\client\module\impl\render\FrostWardrobeModule.java" "$tools\frostui\src\net\spectre\client\module\impl\render\MediaBaseFinderModule.java" "$tools\frostui\src\net\spectre\client\module\impl\render\EntityBaseFinderModule.java" "$tools\frostui\src\net\spectre\client\module\impl\render\PetModule.java" "$tools\frostui\src\net\spectre\client\module\impl\combat\PvpBotModule.java" "$tools\frostui\src\net\spectre\client\module\impl\render\FrostSky.java" "$tools\frostui\src\net\spectre\client\module\impl\render\SnowTrailModule.java" "$tools\frostui\src\net\spectre\client\module\FrostSusChunk.java" "$tools\frostui\src\net\spectre\client\module\FrostVanishFx.java" "$tools\frostui\src\net\spectre\client\module\FrostEsp.java" "$tools\frostui\src\net\spectre\client\module\FrostAmethyst.java" "$tools\frostui\src\net\spectre\client\module\impl\render\FrostSightModule.java" "$tools\frostui\src\net\spectre\client\module\impl\render\character\designs\FrostCharacters.java"; if ($LASTEXITCODE) { throw 'javac Frost modules failed' }
& $py -I "$tools\frostui\gen_frostpack.py" $mc "$na\frostpack"; if ($LASTEXITCODE) { throw 'gen_frostpack failed' }
& $py -I "$tools\frostui\gen_frostsight.py" $mc "$na\frostsight"; if ($LASTEXITCODE) { throw 'gen_frostsight failed' }
& $py -I "$tools\frostui\gen_wardrobe.py" | Out-Null; if ($LASTEXITCODE) { throw 'gen_wardrobe failed' }
& "$jdk\javac.exe" --release 25 -cp $asm -d "$work\patch" "$tools\frostui\Patch.java" "$tools\frostui\Verify.java"; if ($LASTEXITCODE) { throw 'javac Patch failed' }
Remove-Item -Recurse -Force "$na\classes" -ErrorAction SilentlyContinue
& "$jdk\java.exe" -cp "$asm;$work\patch" Patch $ox "$na\classes"; if ($LASTEXITCODE) { throw 'Patch failed' }
# Xray with Sodium: two mixins compiled against Sodium (any Sodium for 26.2; the 26.2 test instance has one) and Sponge Mixin
$sodium = (Get-ChildItem "$env:APPDATA\.minecraft\instances\Spectre-26.2-cmp\mods\sodium-*.jar", "$env:APPDATA\.minecraft\mods\sodium-*.jar" -ErrorAction SilentlyContinue | Select-Object -First 1).FullName
$mixinJar = (Get-ChildItem "$env:APPDATA\.minecraft\libraries\net\fabricmc\sponge-mixin" -Recurse -Filter 'sponge-mixin-*.jar' | Sort-Object Name | Select-Object -Last 1).FullName
& "$jdk\javac.exe" --release 25 -nowarn -proc:none -cp "$ox;$work\decor;$mc;$fl;$mclibs;$sodium;$mixinJar" -d "$work\decor" "$tools\frostui\src\net\spectre\client\mixin\frost\FrostSodiumMeshingMixin.java" "$tools\frostui\src\net\spectre\client\mixin\frost\FrostSodiumCullMixin.java" "$tools\frostui\src\net\spectre\client\mixin\frost\FrostCapeMixin.java" "$tools\frostui\src\net\spectre\client\mixin\frost\FrostToolSkinMixin.java"; if ($LASTEXITCODE) { throw 'javac Frost mixins failed' }
Copy-Item "$work\decor\net" "$na\classes" -Recurse -Force
& $py -I "$tools\gen.py" $ox $na | Out-Null; if ($LASTEXITCODE) { throw 'gen failed' }
& $py -I "$tools\frostui\gen_gui.py" $na | Out-Null
& $py -I "$tools\frostui\gen_night.py" $na | Out-Null; if ($LASTEXITCODE) { throw 'gen_night failed' }
$out = Join-Path (Split-Path (Split-Path $tools)) 'build\tmp.jar'
& $py -I "$tools\patch.py" $Orig $out | Out-Null
& "$jdk\java.exe" -cp "$asm;$work\patch" Verify $out net/spectre/client/gui/WorkspaceMascot.class net/spectre/client/gui/ClickGuiRenderer.class net/spectre/client/gui/SurfaceBackground.class net/spectre/client/gui/FrostDecor.class net/spectre/client/gui/mainmenu/DuskScene.class net/spectre/client/gui/HudChrome.class net/spectre/client/module/BuiltinModuleProvider.class net/spectre/client/module/impl/render/FrostPackModule.class net/spectre/client/module/impl/render/SnowTrailModule.class 'net/spectre/client/module/impl/render/SnowTrailModule$SnowPrint.class' net/spectre/client/module/FrostSusChunk.class net/spectre/client/module/FrostVanishFx.class net/spectre/client/module/impl/misc/AntiVanishModule.class net/spectre/client/module/impl/render/SusChunkFinderModule.class net/spectre/client/module/impl/render/SkyMesh.class net/spectre/client/module/impl/render/AtmosphereSky.class net/spectre/client/module/impl/render/SkyScenery.class net/spectre/client/module/impl/render/FrostSky.class net/spectre/client/module/FrostEsp.class net/spectre/client/module/FrostAmethyst.class net/spectre/client/module/impl/misc/AmethystBypassModule.class net/spectre/client/module/impl/render/TracersModule.class net/spectre/client/module/impl/render/FrostSightModule.class net/spectre/client/util/TracerEngine.class net/spectre/client/module/impl/render/EspModule.class net/spectre/client/module/impl/render/character/CharacterCatalog.class net/spectre/client/module/impl/render/character/CharacterModule.class net/spectre/client/gui/LoadingScreens.class 'net/spectre/client/module/impl/render/character/designs/FrostCharacters$Snowman.class' 'net/spectre/client/module/impl/render/character/designs/FrostCharacters$Santa.class' net/spectre/client/module/impl/combat/PvpBotModule.class
if ($LASTEXITCODE) { throw 'Verify failed' }
"built $out ($((Get-Item $out).Length) bytes)"
