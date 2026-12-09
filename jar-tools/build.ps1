# Builds build\tmp.jar from the original Spectre jar. Usage: .\handoff\jar-tools\build.ps1 <original.jar>
param([Parameter(Mandatory)] [string] $Orig)
$ErrorActionPreference = 'Stop'
$jdk = "$env:USERPROFILE\.jdks\temurin-26.0.2.1\bin"
$py = "$env:USERPROFILE\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe"
$tools = $PSScriptRoot; $na = "$tools\newassets"
$work = Join-Path $env:TEMP 'doglover-build'; $ox = "$work\orig"
if (-not (Test-Path "$ox\net")) { Add-Type -AssemblyName System.IO.Compression.FileSystem; New-Item -ItemType Directory -Force $ox | Out-Null; [IO.Compression.ZipFile]::ExtractToDirectory($Orig, $ox) }
$lib = "$env:APPDATA\.minecraft\libraries\org\ow2\asm"
$asm = "$lib\asm\9.10.1\asm-9.10.1.jar;$lib\asm-tree\9.10.1\asm-tree-9.10.1.jar;$lib\asm-analysis\9.10.1\asm-analysis-9.10.1.jar"
Remove-Item -Recurse -Force "$work\decor", "$work\patch" -ErrorAction SilentlyContinue
New-Item -ItemType Directory "$work\decor", "$work\patch" | Out-Null
& "$jdk\javac.exe" --release 25 -nowarn -cp "$ox;$ox\META-INF\jars\imgui-java-binding-1.90.0.jar" -d "$work\decor" "$tools\dogui\src\net\spectre\client\gui\DogDecor.java"; if ($LASTEXITCODE) { throw 'javac DogDecor failed' }
& "$jdk\javac.exe" --release 25 -cp $asm -d "$work\patch" "$tools\dogui\Patch.java" "$tools\dogui\Verify.java"; if ($LASTEXITCODE) { throw 'javac Patch failed' }
Remove-Item -Recurse -Force "$na\classes" -ErrorAction SilentlyContinue
& "$jdk\java.exe" -cp "$asm;$work\patch" Patch $ox "$na\classes"; if ($LASTEXITCODE) { throw 'Patch failed' }
Copy-Item "$work\decor\net" "$na\classes" -Recurse -Force
& $py -I "$tools\dogui\gen_gui.py" $na | Out-Null
& $py -I "$tools\dogui\gen_menu.py" $na | Out-Null; if ($LASTEXITCODE) { throw 'gen_menu failed' }
$out = Join-Path (Split-Path (Split-Path $tools)) 'build\tmp.jar'
& $py -I "$tools\patch.py" $Orig $out | Out-Null
& "$jdk\java.exe" -cp "$asm;$work\patch" Verify $out net/spectre/client/gui/WorkspaceMascot.class net/spectre/client/gui/ClickGuiRenderer.class net/spectre/client/gui/SurfaceBackground.class net/spectre/client/gui/DogDecor.class net/spectre/client/gui/mainmenu/DuskScene.class net/spectre/client/gui/HudChrome.class
if ($LASTEXITCODE) { throw 'Verify failed' }
"built $out ($((Get-Item $out).Length) bytes)"
