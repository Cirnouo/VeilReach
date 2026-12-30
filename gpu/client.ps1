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
$javaArguments = @()
$environment = @{}
if ($env:VR_SOFTWARE_OPENGL -eq '1') {
    $projectRoot = Split-Path -Parent $PSScriptRoot
    $mesa = & mise -C $projectRoot where github:pal1000/mesa-dist-win
    if ($LASTEXITCODE -or !$mesa) {
        throw 'Mesa is required for VR_SOFTWARE_OPENGL=1. Run mise install from the project root.'
    }
    $dllDir = Join-Path $mesa 'x64'
    $openGl = Join-Path $dllDir 'opengl32.dll'
    if (!(Test-Path -LiteralPath $openGl -PathType Leaf)) {
        throw "Mesa OpenGL library is missing: $openGl"
    }
    $javaArguments += "-Dorg.lwjgl.opengl.libname=$openGl"
    $environment['SDL_OPENGL_LIBRARY'] = $openGl
    $environment['GALLIUM_DRIVER'] = 'llvmpipe'
    $environment['PATH'] = "$dllDir;$env:PATH"
}
[pscustomobject]@{
    GameArguments = @('--assetsDir',$assets,'--assetIndex','34','--width','1088','--height','720','--username','TestLocal','--accessToken','0','--disableMultiplayer','--disableChat')
    JavaArguments = $javaArguments
    Environment = $environment
}
