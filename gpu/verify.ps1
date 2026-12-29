param([string]$Run,[string]$Log)
$ErrorActionPreference = 'Stop'
if ($Log -notmatch 'VEILREACH GRAPHICS PASS') { throw 'Incomplete graphical run' }
foreach ($event in 'GUI PASS','KEY EVENTS PASS','NATIVE ATTACK PASS','SETTINGS KEY PASS') {
    if ($Log -notmatch $event) { throw "Missing event $event" }
}
foreach ($name in 'settings','blocks','types','menu-blocks','menu-types','compact','preview-1','preview-2','preview-3','preview-4','gallery','far','near','wall','entities') {
    if ((Get-Item -LiteralPath "$Run/screenshots/$name.png").Length -lt 1024) { throw "Missing or empty screenshot $name" }
}
