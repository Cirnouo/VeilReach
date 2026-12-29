param([switch]$Stack,[string]$Artifact,[string]$Pack)
& "$PSScriptRoot/test.ps1" -Graphics -Stack:$Stack -Artifact $Artifact -Pack $Pack
