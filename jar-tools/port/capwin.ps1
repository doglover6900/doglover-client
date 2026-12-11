# Brings the Minecraft window forward and saves its client area from the screen. Usage: capwin.ps1 <out.png>
param([Parameter(Mandatory)][string]$Out)
Add-Type -AssemblyName System.Drawing
if (-not ('FrostCap' -as [type])) {
Add-Type @'
using System; using System.Runtime.InteropServices;
public static class FrostCap {
 [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
 [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr h, out RECT r);
 [DllImport("user32.dll")] public static extern bool ClientToScreen(IntPtr h, ref POINT p);
 public struct RECT { public int L, T, R, B; } public struct POINT { public int X, Y; } }
'@
}
$p = Get-Process java -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like 'Minecraft*' } | Select-Object -First 1
$h = $p.MainWindowHandle; [FrostCap]::SetForegroundWindow($h) | Out-Null; Start-Sleep -Milliseconds 1200
$r = New-Object FrostCap+RECT; [FrostCap]::GetClientRect($h, [ref]$r) | Out-Null
$pt = New-Object FrostCap+POINT; [FrostCap]::ClientToScreen($h, [ref]$pt) | Out-Null
$bmp = New-Object Drawing.Bitmap $r.R, $r.B; $g = [Drawing.Graphics]::FromImage($bmp); $g.CopyFromScreen($pt.X, $pt.Y, 0, 0, $bmp.Size); $g.Dispose()
$bmp.Save($Out); $bmp.Dispose(); $Out
