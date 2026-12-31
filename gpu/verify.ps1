param([string]$Run,[string]$Log)
$ErrorActionPreference = 'Stop'
if ($Log -notmatch 'VEILREACH GRAPHICS PASS') { throw 'Incomplete graphical run' }
foreach ($event in 'HOVER PREVIEW PASS wide','HOVER PREVIEW PASS compact','PAINTING SEARCH PASS menu','PAINTING SEARCH PASS world','PAINTING DRAG PASS menu','PAINTING DRAG PASS world','SWITCHER PASS','NAME CHECK PASS','DRAG PASS blocks','DRAG PASS entities','GUI PASS','KEY EVENTS PASS','NATIVE ATTACK PASS','CREATIVE BREAK PASS','SURVIVAL BREAK PASS','TOOL CHANGE PASS','PLAYER OCCLUSION SIGN EDIT PASS','SETTINGS KEY PASS') {
    if ($Log -notmatch $event) { throw "Missing event $event" }
}
foreach ($name in 'menu-painting','world-painting','switcher','compact-switcher','menu-settings','localized','settings','blocks','types','menu-blocks','menu-types','compact','hover-wait','hover-table','hover-moved','hover-player','hover-outside','gallery','far','near','wall','entities') {
    if ((Get-Item -LiteralPath "$Run/screenshots/$name.png").Length -lt 1024) { throw "Missing or empty screenshot $name" }
}
# The test client is 1088x720 at scale 2. Sample the interior of each button
# and both outlines to verify the rendered states, including the active mining state.
Add-Type -AssemblyName System.Drawing
function Test-LockPixel([Drawing.Bitmap]$image,[int]$x,[int]$y) {
    $color=$image.GetPixel($x,$y)
    return ($color.R -ge 250 -and [Math]::Abs($color.G-188) -le 3 -and [Math]::Abs($color.B-24) -le 3)
}
function Test-Hover([string]$name,[int]$x,[int]$y,[bool]$table,[bool]$player) {
    $shot=[Drawing.Bitmap]::new("$Run/screenshots/$name.png")
    try {
        $lit=$table -or $player
        if ((Test-LockPixel $shot ($x*2-6) ($y*2+22)) -ne $lit -or
            (Test-LockPixel $shot ($x*2+6) ($y*2+22)) -ne $lit) {
            throw "Hover cue is not following the expected pointer in $name"
        }
        if ((Test-LockPixel $shot 811 279) -ne $table -or (Test-LockPixel $shot 912 263) -ne $player) {
            throw "Unexpected locked outline in $name"
        }
        if ($name -eq 'hover-moved' -and (Test-LockPixel $shot 798 344)) {throw 'Cue left at old pointer'}
        if ($name -eq 'hover-outside' -and (Test-LockPixel $shot 968 332)) {throw 'Cue remained on player'}
    } finally { $shot.Dispose() }
}
Test-Hover hover-wait 402 161 $false $false
Test-Hover hover-table 402 161 $true $false
Test-Hover hover-moved 416 165 $true $false
Test-Hover hover-player 487 155 $false $true
Test-Hover hover-outside 451 156 $false $false
$compact=[Drawing.Bitmap]::new("$Run/screenshots/compact.png")
try {
    if (!(Test-LockPixel $compact 147 192) -or !(Test-LockPixel $compact 165 192)) {throw 'Compact hover failed'}
} finally { $compact.Dispose() }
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
Write-Host 'MOUSE ICON PASS hover timing, pointer tracking, exit, compact layout and in-world HUD'
$aimProgress=[Drawing.Bitmap]::new("$Run/screenshots/aim-progress.png")
try {
    $filled=Test-LockPixel $aimProgress 533 400
    $empty=Test-LockPixel $aimProgress 554 400
    $mouse=(Test-LockPixel $aimProgress 538 394) -or (Test-LockPixel $aimProgress 550 394)
    if (!$filled -or $empty -or $mouse) {
        throw 'Expected a partially filled bar at the mouse cue position during aim'
    }
    $track=$aimProgress.GetPixel(554,400)
    if ([Math]::Abs($track.R-40) -gt 2 -or [Math]::Abs($track.G-40) -gt 2 -or [Math]::Abs($track.B-40) -gt 2) {
        throw 'Missing the empty part of the aim progress track'
    }
} finally { $aimProgress.Dispose() }
Write-Host 'AIM PROGRESS PASS in-world progress bar and mouse cue'
foreach ($screen in 'container','hopper','furnace','shulker','pause') {
    $withOverlay=[Drawing.Bitmap]::new("$Run/screenshots/$screen-background.png")
    $withoutOverlay=[Drawing.Bitmap]::new("$Run/screenshots/$screen-background-disabled.png")
    try {
        $changed=0
        for ($y=90;$y -lt 600;$y+=4) {
            for ($x=24;$x -lt 1064;$x+=4) {
                # Exclude the center panel and sample the exposed world on both sides.
                if ($x -ge 344 -and $x -le 744) { continue }
                $on=$withOverlay.GetPixel($x,$y)
                $off=$withoutOverlay.GetPixel($x,$y)
                if ($screen -eq 'pause') {
                    # The vanilla pause blur mixes the outline with neighboring colors.
                    $delta=[Math]::Max([Math]::Abs($on.R-$off.R),[Math]::Max([Math]::Abs($on.G-$off.G),[Math]::Abs($on.B-$off.B)))
                    if ($delta -gt 15) { $changed++ }
                } elseif ($on.B-$on.R -gt 25 -and $on.B-$off.B -gt 15) {
                    $changed++
                }
            }
        }
        $minimum=if ($screen -eq 'pause') { 500 } else { 60 }
        if ($changed -lt $minimum) { throw "Missing $screen background overlay ($changed changed samples)" }
    } finally {
        $withOverlay.Dispose()
        $withoutOverlay.Dispose()
    }
    Write-Host "WORLD SCREEN BACKGROUND GRAPHICS PASS $screen"
}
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
