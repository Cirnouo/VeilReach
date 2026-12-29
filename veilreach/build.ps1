param(
    [Parameter(Mandatory=$true)][string]$MinecraftJar,
    [Parameter(Mandatory=$true)][string]$LibraryDirectory,
    [string]$Jdk = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
$MinecraftJar = (Resolve-Path -LiteralPath $MinecraftJar).Path
$LibraryDirectory = (Resolve-Path -LiteralPath $LibraryDirectory).Path
$javac = Join-Path $Jdk 'bin/javac.exe'
$jar = Join-Path $Jdk 'bin/jar.exe'
$build = Join-Path $PSScriptRoot 'build'
$classes = Join-Path $build ('classes-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = Get-ChildItem (Join-Path $PSScriptRoot 'src/main/java') -Recurse -Filter '*.java'
& $javac --release 25 -proc:none -encoding UTF-8 -classpath "$MinecraftJar;$LibraryDirectory\*" -d $classes $sources.FullName
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
$archive = Join-Path $build 'VeilReach-1.1.0+mc26.3-fabric.jar'
& $jar --create --file $archive -C $classes . -C (Join-Path $PSScriptRoot 'src/main/resources') .
if ($LASTEXITCODE -ne 0) { throw 'Packaging failed' }
Get-FileHash -Algorithm SHA256 -LiteralPath $archive | Format-List

