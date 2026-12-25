# Opens two game windows on this computer, each with its own saves (profiles "test-a" and
# "test-b"), and plays a list of steps against them. Input is posted to the windows, so the real
# mouse and keyboard are left alone. Run "gradlew stage" first.
# usage: two-windows.ps1 -Game <game jar> -Steps "a ready; a click 0.1 0.05; b shot joined; b key D 300"
#   steps as in drive-windows.ps1, each starting with the window it is for; "both wait MS" waits;
#   "a size W H" resizes a window; "a close" closes a window the way its own close button does
# Pictures go to run/two/, each window's output to run/two/<window>/logs/latest.log.
param([Parameter(Mandatory)][string]$Game, [Parameter(Mandatory)][string]$Steps)
$ErrorActionPreference = 'Stop'
$env:ALSOFT_DRIVERS = 'null' # nothing is heard, whatever the settings say
$Game = (Resolve-Path $Game).Path
$root = Split-Path $PSScriptRoot
$out = "$root\run\two"
$java = (Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium\*17*\bin\java.exe" | Select-Object -First 1).FullName
if ($env:JAVA17) { $java = $env:JAVA17 }
if (-not $java) { 'Set JAVA17 to a Java 17 java.exe'; exit 1 }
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
  [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int w, int t, uint f);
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
[void][Drive]::SetProcessDPIAware()
$vk = @{ SPACE = 0x20; ENTER = 0x0D; ESC = 0x1B; F6 = 0x75; LEFT = 0x25; UP = 0x26; RIGHT = 0x27; DOWN = 0x28 }
function Start-Window([string]$Id, [string]$Name, [string]$Class) {
    $dir = "$out\$Id"
    New-Item -ItemType Directory -Force $dir | Out-Null
    foreach ($d in 'lib', 'mods') {
        if (Test-Path "$dir\$d") { Remove-Item -Recurse -Force "$dir\$d" }
        Copy-Item -Recurse "$root\run\game\$d" "$dir\$d"
    }
    # Known settings, so that every run starts from the same screen.
    $save = "$env:APPDATA\.spdcoop\spd-coop-test-$Id"
    New-Item -ItemType Directory -Force $save | Out-Null
    $xml = "<?xml version=`"1.0`" encoding=`"UTF-8`"?>`n<!DOCTYPE properties SYSTEM `"http://java.sun.com/dtd/properties.dtd`">`n<properties>`n"
    $set = @{ version = '937'; intro = 'false'; fullscreen = 'false'; spdcoop_name = $Name; spdcoop_class = $Class; spdcoop_attack_mode = 'AUTO'; spdcoop_tutorial_topics = 'realtime|controller|controller-pad|coop'; spdcoop_tips = 'false'; spdcoop_port = '25599'; spdcoop_address = 'localhost:25599'; music = 'false'; sound = 'false' }
    foreach ($k in $set.Keys) { $xml += "<entry key=`"$k`">$($set[$k])</entry>`n" }
    [IO.File]::WriteAllText("$save\settings.xml", $xml + "</properties>`n")
    $i = New-Object Diagnostics.ProcessStartInfo $java, "-Dspdcoop.profile=test-$Id -cp lib\* spdcoop.loader.Main --game `"$Game`""
    $i.WorkingDirectory = $dir; $i.UseShellExecute = $false; $i.CreateNoWindow = $true
    [Diagnostics.Process]::Start($i)
}
function Get-Shot([IntPtr]$H) {
    $r = New-Object Drive+Rect; [void][Drive]::GetWindowRect($H, [ref]$r)
    if ($r.R - $r.L -lt 100) { return $null }
    $b = New-Object Drawing.Bitmap ($r.R - $r.L), ($r.B - $r.T)
    $g = [Drawing.Graphics]::FromImage($b); $dc = $g.GetHdc(); [void][Drive]::PrintWindow($H, $dc, 2); $g.ReleaseHdc($dc); $g.Dispose()
    $b
}
$p = @{}; $h = @{}
try {
    $p.a = Start-Window a ann WARRIOR
    $p.b = Start-Window b bob MAGE
    foreach ($id in 'a', 'b') {
        $h[$id] = [IntPtr]::Zero; $end = (Get-Date).AddSeconds(40)
        while ($h[$id] -eq [IntPtr]::Zero -and (Get-Date) -lt $end -and -not $p[$id].HasExited) { Start-Sleep -Milliseconds 200; $h[$id] = [Drive]::Find($p[$id].Id) }
        if ($h[$id] -eq [IntPtr]::Zero) { "window $id did not open"; exit 1 }
    }
    foreach ($step in $Steps -split ';') {
        $s = $step.Trim() -split '\s+'
        if (-not $s[0]) { continue }
        $w = $s[0]; $a = $s[1..($s.Count - 1)]
        if ($a[0] -eq 'wait') { Start-Sleep -Milliseconds ([int]$a[1]); continue }
        if ($p[$w].HasExited) { "window $w closed before: $step"; exit 1 }
        $win = $h[$w]
        switch ($a[0]) {
            'ready' {
                $until = (Get-Date).AddSeconds(30); $colours = 0
                while ($colours -lt 40 -and (Get-Date) -lt $until) {
                    Start-Sleep -Milliseconds 300
                    $b = Get-Shot $win; if (-not $b) { continue }
                    $seen = @{}; for ($x = 20; $x -lt $b.Width - 20; $x += 37) { for ($y = 50; $y -lt $b.Height - 20; $y += 37) { $seen[$b.GetPixel($x, $y).ToArgb()] = 1 } }
                    $colours = $seen.Count; $b.Dispose()
                }
                Start-Sleep -Milliseconds 1500
            }
            'shot' { $b = Get-Shot $win; $b.Save("$out\$($a[1]).png"); $b.Dispose(); "saved $($a[1]).png" }
            'click' {
                $c = New-Object Drive+Rect; [void][Drive]::GetClientRect($win, [ref]$c)
                $l = [Drive]::Pos([int]([double]$a[1] * $c.R), [int]([double]$a[2] * $c.B))
                [void][Drive]::PostMessage($win, 0x0200, [IntPtr]::Zero, $l); Start-Sleep -Milliseconds 60
                [void][Drive]::PostMessage($win, 0x0201, [IntPtr]1, $l); Start-Sleep -Milliseconds 90
                [void][Drive]::PostMessage($win, 0x0202, [IntPtr]::Zero, $l); Start-Sleep -Milliseconds 300
            }
            'key' {
                $code = if ($vk.ContainsKey($a[1])) { $vk[$a[1]] } else { [int][char]$a[1].ToUpper() }
                $hold = if ($a.Count -gt 2) { [int]$a[2] } else { 80 }
                [void][Drive]::PostMessage($win, 0x0100, [IntPtr]$code, [Drive]::KeyL($code, $false)); Start-Sleep -Milliseconds $hold
                [void][Drive]::PostMessage($win, 0x0101, [IntPtr]$code, [Drive]::KeyL($code, $true)); Start-Sleep -Milliseconds 200
            }
            'size' { [void][Drive]::SetWindowPos($win, [IntPtr]::Zero, 0, 0, [int]$a[1], [int]$a[2], 0x16) }
            'close' { [void][Drive]::PostMessage($win, 0x0010, [IntPtr]::Zero, [IntPtr]::Zero) }
            default { "unknown step: $step"; exit 1 }
        }
    }
} finally {
    foreach ($x in $p.Values) { if ($x -and -not $x.HasExited) { Stop-Process -Id $x.Id -Confirm:$false; $x.WaitForExit() } }
}
'DRIVE DONE'
