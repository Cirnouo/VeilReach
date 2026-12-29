param(
    [string]$Dependencies = $env:VR_DEPS,
    [string]$Instance = $env:VR_INSTANCE,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Artifact,
    [switch]$WithoutLibrary,
    [switch]$WithApi,
    [switch]$Graphics,
    [switch]$Stack,
    [string[]]$ExtraMods = @(),
    [string]$SeedConfig,
    [string]$Pack,
    [string]$RunRoot = "$PSScriptRoot/.runs"
)
$ErrorActionPreference = 'Stop'
$deps = (Resolve-Path -LiteralPath $Dependencies).Path
if (!$Artifact) { $Artifact = & "$PSScriptRoot/veilreach/build.ps1" -Dependencies $deps -Jdk $Jdk }
$Artifact = (Resolve-Path -LiteralPath $Artifact).Path
$run = Join-Path $RunRoot ([guid]::NewGuid().ToString('N'))
$mods = "$run/mods"
$bin = "$run/compiled"
New-Item -ItemType Directory -Path $mods,$bin,"$run/config" | Out-Null
$run = (Resolve-Path -LiteralPath $run).Path
Write-Host "Run directory $run"
if ($SeedConfig) { Get-ChildItem -LiteralPath $SeedConfig -Filter 'veilreach*' -File | Copy-Item -Destination "$run/config" }
$hash = (Get-FileHash -LiteralPath $Artifact).Hash
$loaded = Copy-Item -LiteralPath $Artifact -Destination $mods -PassThru
if ((Get-FileHash -LiteralPath $loaded.FullName).Hash -ne $hash) { throw 'Artifact mismatch' }
Write-Host "Testing $($loaded.Name) $hash"
$cp = "$deps/mc.jar;$deps/objenesis.jar;$deps/libs/*"
if (!$WithoutLibrary) {
    $lib=$env:VR_MALILIB
    if (!$lib) { $lib=(Get-ChildItem -LiteralPath "$Instance/mods" -Filter '*malilib-fabric*.jar' -File | Select-Object -First 1).FullName }
    Copy-Item -LiteralPath $lib -Destination "$mods/malilib.jar"
}
if ($Stack -or $WithApi) { Copy-Item -LiteralPath "$deps/fabric-api.jar" -Destination $mods }
foreach ($mod in $ExtraMods) { Copy-Item -LiteralPath $mod -Destination $mods }
$code = "$PSScriptRoot/veilreach/src/test"
$files = "$code/java"
$game = @('--gameDir',$run,'--version','26.3')
if ($Graphics) {
    $code = "$PSScriptRoot/gpu"
    $files = "$code/src"
    $game += & "$code/client.ps1" -Run $run -Instance $Instance -Stack:$Stack -Pack $Pack
}
$sources = (Get-ChildItem -LiteralPath $files -Filter '*.java' -Recurse).FullName
& "$Jdk/bin/javac.exe" --release 25 -proc:none -encoding UTF-8 -cp "$cp;$mods/*" -d $bin $sources
if ($LASTEXITCODE) { throw 'Test compilation failed' }
& "$Jdk/bin/jar.exe" --create --file "$mods/checks.jar" -C $bin . -C "$code/resources" .
if ($LASTEXITCODE) { throw 'Test packaging failed' }
Push-Location $run
try {
    $env:ALSOFT_DRIVERS = 'null'
    $vm = @('-Xmx2500M','-XX:ActiveProcessorCount=6','-XX:StackShadowPages=32','--enable-native-access=ALL-UNNAMED','-Djava.awt.headless=true','-Dfile.encoding=UTF-8')
    & "$Jdk/bin/java.exe" @vm -cp $cp net.fabricmc.loader.impl.launch.knot.KnotClient @game *> game.log
    $exitCode = $LASTEXITCODE
    Get-Content -LiteralPath game.log -Tail 14
    if ($exitCode) { throw "Client exited with $exitCode" }
    $log = Get-Content -Raw -LiteralPath game.log
    if ($Graphics) {
        & "$code/verify.ps1" -Run $run -Log $log
    } elseif ($log -notmatch 'VEILREACH PASS [1-9][0-9]* checks' -or $log -notmatch 'CLIENT CHECKS PASS') {
        throw 'Incomplete headless run'
    }
    Write-Host "PASSED $hash"
} finally { Pop-Location }
