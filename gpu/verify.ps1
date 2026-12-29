param([string]$Run,[string]$Log)
$ErrorActionPreference = 'Stop'
if ($Log -notmatch 'VEILREACH GRAPHICS PASS') { throw 'Incomplete graphical run' }
foreach ($event in 'INDEPENDENT PREVIEW PASS wide','INDEPENDENT PREVIEW PASS compact','PAINTING SEARCH PASS menu','PAINTING SEARCH PASS world','PAINTING DRAG PASS menu','PAINTING DRAG PASS world','SWITCHER PASS','NAME CHECK PASS','DRAG PASS blocks','DRAG PASS entities','GUI PASS','KEY EVENTS PASS','NATIVE ATTACK PASS','SETTINGS KEY PASS') {
    if ($Log -notmatch $event) { throw "Missing event $event" }
}
foreach ($name in 'indicator-gallery','cue-color','cue-icon','cue-text','cue-plain','menu-painting','world-painting','switcher','compact-switcher','menu-settings','localized','settings','blocks','types','menu-blocks','menu-types','compact','preview-1','preview-2','preview-3','preview-4','gallery','far','near','wall','entities') {
    if ((Get-Item -LiteralPath "$Run/screenshots/$name.png").Length -lt 1024) { throw "Missing or empty screenshot $name" }
}
if ($Log -match 'RELOAD PASS') {
    foreach ($name in 'preview-default','preview-pack','preview-restored','world-pack','world-restored') {
        if ((Get-Item -LiteralPath "$Run/screenshots/$name.png").Length -lt 1024) { throw "Missing or empty screenshot $name" }
    }
    Add-Type -AssemblyName System.Drawing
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
