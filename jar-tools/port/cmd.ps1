# Test helper: runs chat commands in the running test game, or enters the first singleplayer world.
# Usage: cmd.ps1 '/time set day' '/give @s stone' ...   |   cmd.ps1 -EnterWorld
param([switch]$EnterWorld, [Parameter(ValueFromRemainingArguments = $true)][string[]]$Commands)
$in = Join-Path $PSScriptRoot 'input.ps1'
if ($EnterWorld) {
    & $in -Click 0.5,0.482; Start-Sleep 2   # Singleplayer on the Frost title screen
    & $in -Click 0.4,0.28; Start-Sleep -Milliseconds 300
    & $in -Click 0.31,0.825; Start-Sleep 15
}
foreach ($c in $Commands) {
    & $in -Vk 0x54,0x14; Start-Sleep -Milliseconds 400   # T opens chat
    $escaped = [regex]::Replace($c, '[+^%~(){}\[\]]', { '{' + $args[0].Value + '}' })
    & $in -Keys $escaped
    & $in -Vk 0x0D,0x1C; Start-Sleep -Milliseconds 600   # Enter
}
