param([string]$Run,[string]$Log)
$ErrorActionPreference = 'Stop'
if ($Log -notmatch 'VEILREACH GRAPHICS PASS') { throw 'Incomplete graphical run' }
foreach ($event in 'GUI PASS','KEY EVENTS PASS','NATIVE ATTACK PASS','SETTINGS KEY PASS') {
    if ($Log -notmatch $event) { throw "Missing event $event" }
}
foreach ($name in 'settings','blocks','types','menu-blocks','menu-types','compact','preview-1','preview-2','preview-3','preview-4','gallery','far','near','wall','entities') {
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
        $changed=0
        $leftover=0
        for ($x=748;$x -lt 876;$x+=2) {
            for ($y=250;$y -lt 394;$y+=2) {
                $normal=$base.GetPixel($x,$y).ToArgb()
                if ($normal -ne $packed.GetPixel($x,$y).ToArgb()) { $changed++ }
                if ($normal -ne $after.GetPixel($x,$y).ToArgb()) { $leftover++ }
            }
        }
        Write-Host "Workbench samples changed=$changed residual=$leftover"
        if ($changed -lt 150 -or $leftover -gt 20) { throw 'Workbench appearance did not change and restore' }
    } finally { $base.Dispose(); $packed.Dispose(); $after.Dispose() }
}
