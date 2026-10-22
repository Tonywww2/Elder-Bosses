#Requires -Version 5.1
<#
.SYNOPSIS
Build both default JARs and dry-run CurseForge publishing without uploading.
#>
[CmdletBinding()]
param(
    [string]$JavaHome,
    [ValidateSet('release', 'beta', 'alpha')]
    [string]$ReleaseType
)

$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'publish.ps1') -DryRun @PSBoundParameters
