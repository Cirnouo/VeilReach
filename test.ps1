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
    [string]$ReloadPack,
    [switch]$Restart,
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
$client = $null
if ($Graphics) {
    $code = "$PSScriptRoot/gpu"
    $files = "$code/src"
    if ($Restart) {New-Item "$run/check-restart" -ItemType File|Out-Null}
    if ($ReloadPack) {
        New-Item -ItemType Directory -Path "$run/resourcepacks" -Force | Out-Null
        Copy-Item -LiteralPath $ReloadPack -Destination "$run/resourcepacks/reload.zip"
    }
    $client = & "$code/client.ps1" -Run $run -Instance $Instance -Stack:$Stack -Pack $Pack
    $game += $client.GameArguments
}
$sources = (Get-ChildItem -LiteralPath $files -Filter '*.java' -Recurse).FullName
& "$Jdk/bin/javac.exe" --release 25 -proc:none -encoding UTF-8 -cp "$cp;$mods/*" -d $bin $sources
if ($LASTEXITCODE) { throw 'Test compilation failed' }
& "$Jdk/bin/jar.exe" --create --file "$mods/checks.jar" -C $bin . -C "$code/resources" .
if ($LASTEXITCODE) { throw 'Test packaging failed' }
$previousLegacy = $env:VR_LEGACY
Push-Location $run
try {
    if (!$env:VR_LEGACY -and (Test-Path -LiteralPath "$deps/legacy.jar" -PathType Leaf)) {
        $env:VR_LEGACY = "$deps/legacy.jar"
    }
    $env:ALSOFT_DRIVERS = 'null'
    $vm = @('-Xmx2500M','-XX:ActiveProcessorCount=6','-XX:StackShadowPages=32','--enable-native-access=ALL-UNNAMED','-Djava.awt.headless=true','-Dfile.encoding=UTF-8')
    $previousGraphicsEnv = @{}
    try {
        if ($client) {
            $vm += $client.JavaArguments
            foreach ($entry in $client.Environment.GetEnumerator()) {
                $previousGraphicsEnv[$entry.Key] = [Environment]::GetEnvironmentVariable($entry.Key)
                [Environment]::SetEnvironmentVariable($entry.Key, $entry.Value)
            }
        }
        & "$Jdk/bin/java.exe" @vm -cp $cp net.fabricmc.loader.impl.launch.knot.KnotClient @game *> game.log
        $exitCode = $LASTEXITCODE
    } finally {
        foreach ($entry in $previousGraphicsEnv.GetEnumerator()) {
            [Environment]::SetEnvironmentVariable($entry.Key, $entry.Value)
        }
    }
    Get-Content -LiteralPath game.log -Tail 14
    if ($exitCode) { throw "Client exited with $exitCode" }
    $log = Get-Content -Raw -LiteralPath game.log
    if ($Restart) {
        if ($log -notmatch 'RESTART PASS') {throw 'Restart failed'}
    } elseif ($Graphics) {
        if ($ReloadPack -and $log -notmatch 'RELOAD PASS') {throw 'Reload failed'}
        & "$code/verify.ps1" -Run $run -Log $log
    } elseif ($log -notmatch 'VEILREACH PASS [1-9][0-9]* checks' -or $log -notmatch 'CLIENT CHECKS PASS') {
        throw 'Incomplete headless run'
    }
    Write-Host "PASSED $hash"
} finally {
    $env:VR_LEGACY = $previousLegacy
    Pop-Location
}
