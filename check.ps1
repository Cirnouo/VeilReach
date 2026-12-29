$ErrorActionPreference = 'Stop'
$jar = & "$PSScriptRoot/veilreach/build.ps1"
& "$PSScriptRoot/test.ps1" -Artifact $jar
& "$PSScriptRoot/test.ps1" -Graphics -Artifact $jar
& "$PSScriptRoot/standalone.ps1" -Artifact $jar
