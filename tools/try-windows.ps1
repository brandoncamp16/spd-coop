# Starts the packaged mod the way a player would, saves a picture of its window, then closes it.
# usage: try-windows.ps1 -Game <folder of the official Windows game, or its jar>
param([Parameter(Mandatory)][string]$Game)
$ErrorActionPreference = 'Stop'
$env:ALSOFT_DRIVERS = 'null' # nothing is heard, whatever the settings say
$Game = (Resolve-Path $Game).Path
$root = Split-Path $PSScriptRoot
$out = "$root\run\player"
if (Test-Path "$out\mod") { Remove-Item "$out\mod" -Recurse -Force -Confirm:$false }
New-Item -ItemType Directory -Force $out | Out-Null
Expand-Archive (Get-ChildItem "$root\dist\spd-coop-windows-*.zip" | Select-Object -Last 1) "$out\mod"
$mod = "$out\mod\spd-coop"
function Get-Hashes { (Get-ChildItem $Game -Recurse -File | Get-FileHash | ForEach-Object { $_.Hash + $_.Path }) -join "`n" }
$before = Get-Hashes
Add-Type -AssemblyName System.Drawing
Add-Type -TypeDefinition @'
using System; using System.Text; using System.Runtime.InteropServices;
public class Win {
  public delegate bool Each(IntPtr h, IntPtr l);
  public struct Rect { public int L, T, R, B; }
  [DllImport("user32.dll")] static extern bool EnumWindows(Each e, IntPtr l);
  [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
  [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out Rect r);
  [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint f);
  public static string Title(IntPtr h) { var s = new StringBuilder(200); GetWindowText(h, s, 200); return s.ToString(); }
  public static IntPtr Find(uint pid) {
    IntPtr found = IntPtr.Zero;
    EnumWindows((h, l) => { uint q; GetWindowThreadProcessId(h, out q);
      if (q == pid && IsWindowVisible(h) && Title(h).Length > 0) { found = h; return false; } return true; }, IntPtr.Zero);
    return found; }
}
'@
# start.bat returns at once, so find the game it started by the path of its Java.
Start-Process cmd.exe -WindowStyle Hidden -ArgumentList '/c', "`"`"$mod\start.bat`" --game `"$Game`"`""
$java = "$mod\runtime\bin\javaw.exe"; $p = $null; $end = (Get-Date).AddSeconds(15)
while (-not $p -and (Get-Date) -lt $end) { Start-Sleep -Milliseconds 100; $p = Get-Process javaw -ErrorAction SilentlyContinue | Where-Object Path -eq $java | Select-Object -First 1 }
if (-not $p) { 'start.bat did not start the game'; exit 1 }
$title = ''; $colours = 0
try {
    $end = (Get-Date).AddSeconds(45)
    while ((Get-Date) -lt $end -and -not $p.HasExited -and $colours -lt 40) {
        Start-Sleep -Milliseconds 300
        $h = [Win]::Find($p.Id); if ($h -eq [IntPtr]::Zero) { continue }
        $title = [Win]::Title($h); $r = New-Object Win+Rect; [void][Win]::GetWindowRect($h, [ref]$r)
        if ($r.R - $r.L -lt 100) { continue }
        $b = New-Object Drawing.Bitmap ($r.R - $r.L), ($r.B - $r.T)
        $g = [Drawing.Graphics]::FromImage($b); $dc = $g.GetHdc(); [void][Win]::PrintWindow($h, $dc, 2); $g.ReleaseHdc($dc)
        # A loaded screen has many colours; a blank or loading window has few.
        $seen = @{}; for ($x = 20; $x -lt $b.Width - 20; $x += 23) { for ($y = 50; $y -lt $b.Height - 20; $y += 23) { $seen[$b.GetPixel($x, $y).ToArgb()] = 1 } }
        $colours = $seen.Count; $b.Save("$out\window.png"); $g.Dispose(); $b.Dispose()
    }
} finally { if (-not $p.HasExited) { Stop-Process -Id $p.Id -Confirm:$false; $p.WaitForExit() } }
$same = $before -eq (Get-Hashes)
"title: $title | colours on screen: $colours | game files unchanged: $same"
if ($title -ne 'spd-coop' -or $colours -lt 40 -or -not $same) { "LAUNCH FAILED. For the log, run the same thing with java.exe instead of javaw.exe."; exit 1 }
"LAUNCH PASSED"
