# Sends test input to the running Minecraft window. Coordinates are fractions (0..1) of the game area.
# Usage: input.ps1 -Click 0.5,0.4 | -Drag 0.2,0.2,0.4,0.3 | -Keys '{ESC}' | -Scroll -3 (at -At x,y) | -Vk 0xA1,0x36 [-Hold ms]
param([double[]]$Click, [double[]]$Drag, [string]$Keys, [int]$Scroll, [double[]]$At, [int[]]$Vk, [int]$Hold)
if (-not ('FrostIn' -as [type])) {
Add-Type @'
using System; using System.Runtime.InteropServices;
public static class FrostIn {
 [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
 [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr h, out RECT r);
 [DllImport("user32.dll")] public static extern bool ClientToScreen(IntPtr h, ref POINT p);
 [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
 [DllImport("user32.dll")] public static extern void keybd_event(byte vk, byte sc, uint f, IntPtr e);
 [DllImport("user32.dll")] public static extern void mouse_event(uint f, int dx, int dy, int d, IntPtr e);
 public struct RECT { public int L, T, R, B; } public struct POINT { public int X, Y; } }
'@
}
$p = Get-Process java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
if (-not $p) { throw 'no Minecraft window' }
$h = $p.MainWindowHandle; [FrostIn]::SetForegroundWindow($h) | Out-Null; Start-Sleep -Milliseconds 400
$r = New-Object FrostIn+RECT; [FrostIn]::GetClientRect($h, [ref]$r) | Out-Null
function Move-To([double]$fx, [double]$fy) {
    $pt = New-Object FrostIn+POINT; $pt.X = [int]($r.R * $fx); $pt.Y = [int]($r.B * $fy)
    [FrostIn]::ClientToScreen($h, [ref]$pt) | Out-Null; [FrostIn]::SetCursorPos($pt.X, $pt.Y) | Out-Null; Start-Sleep -Milliseconds 120
}
if ($Click) { Move-To $Click[0] $Click[1]; [FrostIn]::mouse_event(2, 0, 0, 0, [IntPtr]::Zero); Start-Sleep -Milliseconds 80; [FrostIn]::mouse_event(4, 0, 0, 0, [IntPtr]::Zero) }
if ($Drag) {
    Move-To $Drag[0] $Drag[1]; [FrostIn]::mouse_event(2, 0, 0, 0, [IntPtr]::Zero)
    for ($i = 1; $i -le 10; $i++) { Move-To ($Drag[0] + ($Drag[2] - $Drag[0]) * $i / 10) ($Drag[1] + ($Drag[3] - $Drag[1]) * $i / 10) }
    [FrostIn]::mouse_event(4, 0, 0, 0, [IntPtr]::Zero)
}
if ($Scroll) { if ($At) { Move-To $At[0] $At[1] }; [FrostIn]::mouse_event(0x800, 0, 0, 120 * $Scroll, [IntPtr]::Zero) }
if ($Vk) { [FrostIn]::keybd_event([byte]$Vk[0], [byte]$Vk[1], 0, [IntPtr]::Zero); Start-Sleep -Milliseconds ([Math]::Max(100, $Hold)); [FrostIn]::keybd_event([byte]$Vk[0], [byte]$Vk[1], 2, [IntPtr]::Zero) }
if ($Keys) { Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.SendKeys]::SendWait($Keys) }
Start-Sleep -Milliseconds 500
