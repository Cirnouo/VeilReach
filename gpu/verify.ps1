param([string]$Run,[string]$Log)
$ErrorActionPreference = 'Stop'
if ($Log -notmatch 'VEILREACH GRAPHICS PASS') { throw 'Incomplete graphical run' }
foreach ($event in 'SHARED PREVIEW PASS wide','SHARED PREVIEW PASS compact','PAINTING SEARCH PASS menu','PAINTING SEARCH PASS world','PAINTING DRAG PASS menu','PAINTING DRAG PASS world','SWITCHER PASS','NAME CHECK PASS','DRAG PASS blocks','DRAG PASS entities','GUI PASS','KEY EVENTS PASS','NATIVE ATTACK PASS','CREATIVE BREAK PASS','SURVIVAL BREAK PASS','TOOL CHANGE PASS','SETTINGS KEY PASS') {
    if ($Log -notmatch $event) { throw "Missing event $event" }
}
foreach ($name in 'menu-painting','world-painting','switcher','compact-switcher','menu-settings','localized','settings','blocks','types','menu-blocks','menu-types','compact','preview-1','preview-2','preview-3','preview-4','gallery','far','near','wall','entities') {
    if ((Get-Item -LiteralPath "$Run/screenshots/$name.png").Length -lt 1024) { throw "Missing or empty screenshot $name" }
}
# The test client is 1088x720 at scale 2. Sample the interior of each button
# and both outlines to verify the rendered states, including use-only block locks.
Add-Type -AssemblyName System.Drawing
function Test-LockPixel([Drawing.Bitmap]$image,[int]$x,[int]$y) {
    $color=$image.GetPixel($x,$y)
    return ($color.R -ge 250 -and [Math]::Abs($color.G-188) -le 3 -and [Math]::Abs($color.B-24) -le 3)
}
foreach ($mask in 0..3) {
    $shot=[Drawing.Bitmap]::new("$Run/screenshots/preview-$($mask+1).png")
    try {
        $attack=($mask -band 1) -ne 0
        $use=($mask -band 2) -ne 0
        if ((Test-LockPixel $shot 968 456) -ne $attack -or (Test-LockPixel $shot 980 456) -ne $use) {
            throw "Mouse buttons do not match mask $mask"
        }
        if ((Test-LockPixel $shot 811 279) -ne $use -or (Test-LockPixel $shot 912 263) -ne ($mask -ne 0)) {
            throw "Preview outlines do not match mask $mask"
        }
    } finally { $shot.Dispose() }
}
foreach ($name in 'near','entities','mining','wall') {
    $hud=[Drawing.Bitmap]::new("$Run/screenshots/$name.png")
    try {
        $attack=$name -ne 'wall'
        $use=$name -in 'near','entities'
        if ((Test-LockPixel $hud 538 394) -ne $attack -or (Test-LockPixel $hud 550 394) -ne $use) {
            throw "Incorrect in-world mouse buttons in $name"
        }
    } finally { $hud.Dispose() }
}
Write-Host 'MOUSE ICON PASS all four previews and in-world HUD'
if ($Log -match 'RELOAD PASS') {
    foreach ($name in 'preview-default','preview-pack','preview-restored','world-pack','world-restored') {
        if ((Get-Item -LiteralPath "$Run/screenshots/$name.png").Length -lt 1024) { throw "Missing or empty screenshot $name" }
    }
    $base=[Drawing.Bitmap]::new("$Run/screenshots/preview-default.png")
    $packed=[Drawing.Bitmap]::new("$Run/screenshots/preview-pack.png")
    $after=[Drawing.Bitmap]::new("$Run/screenshots/preview-restored.png")
    try {
        # A translucent GUI can fluctuate by one channel level over the live world.
        function Test-PixelChange([Drawing.Color]$a, [Drawing.Color]$b) {
            return [Math]::Abs($a.R-$b.R) -gt 2 -or [Math]::Abs($a.G-$b.G) -gt 2 -or [Math]::Abs($a.B-$b.B) -gt 2
        }
        $changed=0
        $leftover=0
        for ($x=748;$x -lt 876;$x+=2) {
            for ($y=250;$y -lt 394;$y+=2) {
                $normal=$base.GetPixel($x,$y)
                if (Test-PixelChange $normal $packed.GetPixel($x,$y)) { $changed++ }
                if (Test-PixelChange $normal $after.GetPixel($x,$y)) { $leftover++ }
            }
        }
        Write-Host "Workbench samples changed=$changed residual=$leftover"
        if ($changed -lt 150 -or $leftover -gt 20) { throw 'Workbench appearance did not change and restore' }
    } finally { $base.Dispose(); $packed.Dispose(); $after.Dispose() }
}
