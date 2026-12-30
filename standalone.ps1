param([string]$Artifact,[string]$Dependencies=$env:VR_DEPS,[string]$Instance=$env:VR_INSTANCE)
$ErrorActionPreference='Stop'
if (!$Artifact) { $Artifact = & "$PSScriptRoot/veilreach/build.ps1" -Dependencies $Dependencies }
$version=(Get-Content -Raw -LiteralPath "$PSScriptRoot/veilreach/src/main/resources/fabric.mod.json" | ConvertFrom-Json).version
$modPattern='veilreach '+[regex]::Escape($version)+'(?![a-zA-Z0-9.+-])'
$run=Join-Path "$PSScriptRoot/.runs" ([guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path "$run/mods" | Out-Null
Copy-Item -LiteralPath $Artifact -Destination "$run/mods"
$lib=$env:VR_MALILIB
if (!$lib) { $lib=(Get-ChildItem -LiteralPath "$Instance/mods" -Filter '*malilib-fabric*.jar' -File | Select-Object -First 1).FullName }
Copy-Item -LiteralPath $lib -Destination "$run/mods/malilib.jar"
Write-Host "Standalone game $run"
$client = & "$PSScriptRoot/gpu/client.ps1" -Run $run -Instance $Instance
$opts=[System.Diagnostics.ProcessStartInfo]::new("$env:JAVA_HOME/bin/java.exe")
$opts.UseShellExecute=$false
$opts.CreateNoWindow=$true
$opts.WindowStyle='Hidden'
$opts.WorkingDirectory=$run
$opts.Environment['ALSOFT_DRIVERS']='null'
foreach ($entry in $client.Environment.GetEnumerator()) {
    $opts.Environment[$entry.Key] = $entry.Value
}
$vm = @('-Xmx2G','-XX:ActiveProcessorCount=6','--enable-native-access=ALL-UNNAMED','-Dfile.encoding=UTF-8')
$launch = @('-cp',"$Dependencies/mc.jar;$Dependencies/libs/*",'net.fabricmc.loader.impl.launch.knot.KnotClient','--gameDir',$run,'--version','26.3')
foreach ($value in ($vm + $client.JavaArguments + $launch + $client.GameArguments)) {
    $opts.ArgumentList.Add([string]$value)
}
$process=[System.Diagnostics.Process]::Start($opts)
try {
    for ($k=0;$k -lt 90;$k++) {
        Start-Sleep -Seconds 1
        if ($process.HasExited) { throw "Game quit before startup $($process.ExitCode)" }
        if (!(Test-Path -LiteralPath "$run/logs/latest.log")) { continue }
        $log=Get-Content -LiteralPath "$run/logs/latest.log" -Raw
        if ($log -match $modPattern -and $log -match 'Created: .*textures/atlas/gui' -and $log -notmatch 'veilreach_checks|Mixin apply failed') {
            Start-Sleep -Seconds 6
            if ($process.HasExited -or (Test-Path "$run/crash-reports")) { throw "Unexpected startup failure" }
            Write-Host 'STANDALONE PASS'
            return
        }
    }
    throw 'Startup was not confirmed'
} finally {
    if (!$process.HasExited) {
        $null=$process.CloseMainWindow()
        if (!$process.WaitForExit(8500)) { $process.Kill() }
    }
    $process.Dispose()
}
