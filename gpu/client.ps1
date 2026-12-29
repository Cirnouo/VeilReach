param($Run,$Instance,[switch]$Stack,$Pack)
$ErrorActionPreference = 'Stop'
if ($Stack) {
    Get-ChildItem -LiteralPath "$Instance/mods" -File -Filter '*.jar' |
        Where-Object Name -match ' (fast-chest-|sodium-fabric-|iris-fabric-|entityculling-fabric-)' |
        Copy-Item -Destination "$Run/mods"
}
$packs = '["vanilla"]'
if ($Pack) {
    New-Item -ItemType Directory -Path "$Run/resourcepacks" -Force | Out-Null
    Copy-Item -LiteralPath $Pack -Destination "$Run/resourcepacks/test.zip"
    $packs = '["vanilla","file/test.zip"]'
}
@"
preferredGraphicsBackend:"opengl"
onboardAccessibility:false
pauseOnLostFocus:false
renderDistance:4
simulationDistance:5
lang:zh_cn
guiScale:2
maxFps:45
soundCategory_master:0.0
enableVsync:false
tutorialStep:none
resourcePacks:$packs
"@ | Set-Content -LiteralPath "$Run/options.txt" -Encoding utf8NoBOM
$assets = (Resolve-Path -LiteralPath "$Instance/../../assets").Path
@('--assetsDir',$assets,'--assetIndex','34','--width','1088','--height','720','--username','TestLocal','--accessToken','0','--disableMultiplayer','--disableChat')
