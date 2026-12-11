# Asks the running test game for a screenshot of the finished frame and prints its path.
# 26.3 test instance: built-in hook (-Dfrost.autoshot). 26.2: needs the frostshot-test mod in the instance.
param([string]$Instance = 'Spectre-26.3')
$dir = "$env:APPDATA\.minecraft\instances\$Instance"
New-Item -ItemType Directory "$dir\screenshots" -Force | Out-Null
$before = @(Get-ChildItem "$dir\screenshots").Count
Set-Content "$dir\shot.request" 'x'
for ($i = 0; $i -lt 30 -and @(Get-ChildItem "$dir\screenshots").Count -eq $before; $i++) { Start-Sleep -Milliseconds 300 }
Start-Sleep 1
if (@(Get-ChildItem "$dir\screenshots").Count -eq $before) { Remove-Item "$dir\shot.request" -ErrorAction SilentlyContinue; throw 'no screenshot' }
Get-ChildItem "$dir\screenshots" | Sort-Object LastWriteTime | Select-Object -Last 1 | ForEach-Object FullName
