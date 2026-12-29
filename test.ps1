param([string]$Instance='bare',[switch]$WithApi)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
Push-Location $root
try {
$run = Join-Path $root $Instance
$mods = Join-Path $run mods
New-Item -ItemType Directory -Path $mods -Force | Out-Null
$bin = Join-Path $root 'test-out'
New-Item -ItemType Directory -Path $bin -Force | Out-Null
$files=(Get-ChildItem veilreach/src/test/java -Filter '*.java' -Recurse).FullName
$main=(Get-ChildItem veilreach/build/*.jar | Select-Object -First 1).FullName
javac --release 25 -proc:none -encoding UTF-8 -cp "mc.jar;objenesis.jar;libs/*;$main" -d $bin $files
if($LASTEXITCODE -ne 0) {throw "tests compilation"}
Copy-Item -LiteralPath $main -Destination $mods -Force
jar --create --file "$mods/checks.jar" -C $bin . -C veilreach/src/test/resources .
if ($WithApi) {Copy-Item -LiteralPath fabric-api.jar -Destination $mods -Force}
Set-Location $run
java -Xmx2G -XX:StackShadowPages=32 '-Djava.awt.headless=true' '-Dfile.encoding=UTF-8' '-Dfabric.log.level=info' -cp "$root/mc.jar;$root/objenesis.jar;$root/libs/*" net.fabricmc.loader.impl.launch.knot.KnotClient --gameDir $run --version 26.3 *> run.log
Get-Content run.log -Tail 22
if (-not (Select-String -Path run.log -Pattern "VEILREACH PASS")) { throw 'Tests failed' }



} finally { Pop-Location }

