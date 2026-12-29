param(
    [string]$Dependencies = $env:VR_DEPS,
    [string]$MinecraftJar = "$Dependencies/mc.jar",
    [string]$LibraryDirectory = "$Dependencies/libs",
    [string]$Jdk = $env:JAVA_HOME,
    [string]$ModMenu = $env:VR_MODMENU,
    [string]$MaLiLib = $env:VR_MALILIB,
    [string[]]$CompileOnly = @()
)
$ErrorActionPreference = 'Stop'
$MinecraftJar = (Resolve-Path -LiteralPath $MinecraftJar).Path
$LibraryDirectory = (Resolve-Path -LiteralPath $LibraryDirectory).Path
$classes = Join-Path $PSScriptRoot ('build/classes-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = Get-ChildItem "$PSScriptRoot/src/main/java" -Recurse -Filter '*.java'
$resources = "$PSScriptRoot/src/main/resources"
$meta = Get-Content -Raw -LiteralPath "$resources/fabric.mod.json" | ConvertFrom-Json
$version = $meta.version.Split('+')[0]
if (!$MaLiLib) { $MaLiLib=(Get-ChildItem -LiteralPath "$env:VR_INSTANCE/mods" -Filter '*malilib-fabric*.jar' -File | Select-Object -First 1).FullName }
if (!$MaLiLib) { throw 'Set VR_MALILIB to the MaLiLib 26.3 jar path' }
$MaLiLib=(Resolve-Path -LiteralPath $MaLiLib).Path
if (!$ModMenu) { $ModMenu=(Get-ChildItem -LiteralPath "$env:VR_INSTANCE/mods" -Filter '*modmenu*.jar' -File | Select-Object -First 1).FullName }
if (!$ModMenu) { throw 'Set VR_MODMENU to the Mod Menu 26.3 compile-only jar path' }
$cp = (@($ModMenu,$MaLiLib,$MinecraftJar,"$LibraryDirectory/*") + $CompileOnly) -join ';'
& "$Jdk/bin/javac.exe" --release 25 -proc:none -encoding UTF-8 -classpath $cp -d $classes $sources.FullName
if ($LASTEXITCODE) { throw 'Compilation failed' }
$archive = "$PSScriptRoot/build/VeilReach-$version+mc26.3-fabric.jar"
& "$Jdk/bin/jar.exe" --create --date=2026-01-01T00:00:00Z --file $archive -C $classes . -C $resources .
if ($LASTEXITCODE) { throw 'Packaging failed' }
$artifact = Get-Item -LiteralPath $archive
Write-Host "SHA256 $((Get-FileHash -LiteralPath $archive).Hash) $($artifact.Name)"
$artifact.FullName
