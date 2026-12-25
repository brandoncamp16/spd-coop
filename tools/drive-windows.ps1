# Starts the unpacked mod from run/player/mod (made by try-windows.ps1), plays a list of steps
# against its window, then closes it. Input is posted to the window, so the real mouse and
# keyboard are left alone.
# usage: drive-windows.ps1 -Game <game folder or jar> -Steps "wait 4000; shot a; click 0.5 0.6; key SPACE 2000; shot b"
#   click X Y   fractions of the window's inner area      key NAME [ms]   hold a key (W, SPACE, F6...)
#   wait MS     shot NAME   saves run/player/NAME.png
#   ready       waits (up to 30 s) until the window shows a drawn screen, then 1.5 s more for buttons to settle
# The game's output is in run/player/mod/spd-coop/logs/latest.log.
param([Parameter(Mandatory)][string]$Game, [Parameter(Mandatory)][string]$Steps)
$ErrorActionPreference = 'Stop'
$env:ALSOFT_DRIVERS = 'null' # nothing is heard, whatever the settings say
$Game = (Resolve-Path $Game).Path
$root = Split-Path $PSScriptRoot
$out = "$root\run\player"
$mod = "$out\mod\spd-coop"
if (-not (Test-Path "$mod\start.bat")) { 'Run try-windows.ps1 first.'; exit 1 }
Add-Type -AssemblyName System.Drawing
Add-Type -TypeDefinition @'
using System; using System.Text; using System.Runtime.InteropServices;
public class Drive {
  public delegate bool Each(IntPtr h, IntPtr l);
  public struct Rect { public int L, T, R, B; }
  [DllImport("user32.dll")] static extern bool EnumWindows(Each e, IntPtr l);
  [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
  [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr h, out Rect r);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out Rect r);
  [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint f);
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern uint MapVirtualKey(uint code, uint type);
  [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
  public static IntPtr Find(uint pid) {
    IntPtr found = IntPtr.Zero;
    EnumWindows((h, l) => { uint q; GetWindowThreadProcessId(h, out q);
      var s = new StringBuilder(200); GetWindowText(h, s, 200);
      if (q == pid && IsWindowVisible(h) && s.Length > 0) { found = h; return false; } return true; }, IntPtr.Zero);
    return found; }
  public static IntPtr Pos(int x, int y) { return (IntPtr)((y << 16) | (x & 0xFFFF)); }
  public static IntPtr KeyL(uint vk, bool up) {
    uint sc = MapVirtualKey(vk, 0); long l = 1 | (sc << 16); if (up) l |= 0xC0000000L; return (IntPtr)l; }
}
'@
[void][Drive]::SetProcessDPIAware()  # real pixel sizes on scaled displays
$vk = @{ SPACE = 0x20; ENTER = 0x0D; ESC = 0x1B; F6 = 0x75; LEFT = 0x25; UP = 0x26; RIGHT = 0x27; DOWN = 0x28 }
Start-Process cmd.exe -WindowStyle Hidden -ArgumentList '/c', "`"`"$mod\start.bat`" --game `"$Game`"`""
$java = "$mod\runtime\bin\javaw.exe"
$p = $null; $end = (Get-Date).AddSeconds(15)
while (-not $p -and (Get-Date) -lt $end) { Start-Sleep -Milliseconds 100; $p = Get-Process ([IO.Path]::GetFileNameWithoutExtension($java)) -ErrorAction SilentlyContinue | Where-Object Path -eq $java | Select-Object -First 1 }
if (-not $p) { 'start.bat did not start the game'; exit 1 }
try {
    $h = [IntPtr]::Zero; $end = (Get-Date).AddSeconds(30)
    while ($h -eq [IntPtr]::Zero -and (Get-Date) -lt $end) { Start-Sleep -Milliseconds 200; $h = [Drive]::Find($p.Id) }
    if ($h -eq [IntPtr]::Zero) { 'no window'; exit 1 }
    foreach ($step in $Steps -split ';') {
        $a = $step.Trim() -split '\s+'
        if ($p.HasExited) { "game closed before: $step"; exit 1 }
        switch ($a[0]) {
            'wait' { Start-Sleep -Milliseconds ([int]$a[1]) }
            'ready' {
                $until = (Get-Date).AddSeconds(30); $colours = 0
                while ($colours -lt 40 -and (Get-Date) -lt $until) {
                    Start-Sleep -Milliseconds 300
                    $r = New-Object Drive+Rect; [void][Drive]::GetWindowRect($h, [ref]$r)
                    if ($r.R - $r.L -lt 100) { continue }
                    $b = New-Object Drawing.Bitmap ($r.R - $r.L), ($r.B - $r.T)
                    $g = [Drawing.Graphics]::FromImage($b); $dc = $g.GetHdc(); [void][Drive]::PrintWindow($h, $dc, 2); $g.ReleaseHdc($dc)
                    $seen = @{}; for ($x = 20; $x -lt $b.Width - 20; $x += 37) { for ($y = 50; $y -lt $b.Height - 20; $y += 37) { $seen[$b.GetPixel($x, $y).ToArgb()] = 1 } }
                    $colours = $seen.Count; $g.Dispose(); $b.Dispose()
                }
                Start-Sleep -Milliseconds 1500
            }
            'shot' {
                $r = New-Object Drive+Rect; [void][Drive]::GetWindowRect($h, [ref]$r)
                $b = New-Object Drawing.Bitmap ($r.R - $r.L), ($r.B - $r.T)
                $g = [Drawing.Graphics]::FromImage($b); $dc = $g.GetHdc(); [void][Drive]::PrintWindow($h, $dc, 2); $g.ReleaseHdc($dc)
                $b.Save("$out\$($a[1]).png"); $g.Dispose(); $b.Dispose(); "saved $($a[1]).png"
            }
            'click' {
                $c = New-Object Drive+Rect; [void][Drive]::GetClientRect($h, [ref]$c)
                $l = [Drive]::Pos([int]([double]$a[1] * $c.R), [int]([double]$a[2] * $c.B))
                [void][Drive]::PostMessage($h, 0x0200, [IntPtr]::Zero, $l); Start-Sleep -Milliseconds 60
                [void][Drive]::PostMessage($h, 0x0201, [IntPtr]1, $l); Start-Sleep -Milliseconds 90
                [void][Drive]::PostMessage($h, 0x0202, [IntPtr]::Zero, $l); Start-Sleep -Milliseconds 300
            }
            'key' {
                $code = if ($vk.ContainsKey($a[1])) { $vk[$a[1]] } else { [int][char]$a[1].ToUpper() }
                $hold = if ($a.Count -gt 2) { [int]$a[2] } else { 80 }
                [void][Drive]::PostMessage($h, 0x0100, [IntPtr]$code, [Drive]::KeyL($code, $false)); Start-Sleep -Milliseconds $hold
                [void][Drive]::PostMessage($h, 0x0101, [IntPtr]$code, [Drive]::KeyL($code, $true)); Start-Sleep -Milliseconds 200
            }
            default { if ($a[0]) { "unknown step: $step"; exit 1 } }
        }
    }
} finally { if (-not $p.HasExited) { Stop-Process -Id $p.Id -Confirm:$false; $p.WaitForExit() } }
'DRIVE DONE'
