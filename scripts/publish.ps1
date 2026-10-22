#Requires -Version 5.1
<#
.SYNOPSIS
Build and publish both Elder Bosses loader versions to CurseForge.
.DESCRIPTION
Builds the default JARs before showing the upload plan and asking for confirmation.
Uses CURSEFORGE_TOKEN or curseforge.token in the user Gradle properties, just like
JEI-Optimize. DryRun exercises the publishing tasks without uploading any files.
.PARAMETER Yes
Skip the final interactive upload confirmation for unattended use.
.PARAMETER JavaHome
Optional JDK used to launch the wrapper. The Gradle daemon remains pinned to Java 25
by gradle/gradle-daemon-jvm.properties; target runtimes remain Java 17 and Java 21.
.PARAMETER ReleaseType
Override curseforge.releaseType: release, beta or alpha.
.PARAMETER DryRun
Build and validate publishing without an upload or a real API token.
.EXAMPLE
.\scripts\publish.ps1
.EXAMPLE
.\scripts\publish.ps1 -Yes -ReleaseType beta
.EXAMPLE
.\scripts\publish.ps1 -DryRun
#>
[CmdletBinding()]
param(
    [switch]$Yes,
    [string]$JavaHome,
    [ValidateSet('release', 'beta', 'alpha')]
    [string]$ReleaseType,
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$previousJavaHome = $env:JAVA_HOME

function Get-ProjectProperty([string]$Name, [string]$Path) {
    $escaped = [regex]::Escape($Name)
    $line = Get-Content -LiteralPath $Path | Where-Object { $_ -match "^\s*$escaped\s*=" } | Select-Object -First 1
    if ($line) { return ($line -replace "^\s*$escaped\s*=\s*", '').Trim() }
    return $null
}

Push-Location $repoRoot
try {
    if ($JavaHome) {
        if (-not (Test-Path -LiteralPath (Join-Path $JavaHome 'bin\java.exe') -PathType Leaf)) {
            throw "JavaHome '$JavaHome' does not contain bin\java.exe."
        }
        $env:JAVA_HOME = $JavaHome
    }

    $modId = Get-ProjectProperty 'mod.id' 'gradle.properties'
    $modName = Get-ProjectProperty 'mod.name' 'gradle.properties'
    $version = Get-ProjectProperty 'mod.version' 'gradle.properties'
    $projectId = Get-ProjectProperty 'curseforge.projectId' 'gradle.properties'
    if (-not $ReleaseType) { $ReleaseType = Get-ProjectProperty 'curseforge.releaseType' 'gradle.properties' }
    if (-not $modId -or -not $version -or $projectId -notmatch '^\d+$' -or $ReleaseType -notin @('release', 'beta', 'alpha')) {
        throw 'Check mod.id, mod.version, curseforge.projectId and curseforge.releaseType in gradle.properties.'
    }

    $nodes = @(Get-ChildItem -LiteralPath 'versions' -Directory | Where-Object {
        $_.Name -match '-(forge|neoforge)$' -and (Test-Path -LiteralPath (Join-Path $_.FullName 'gradle.properties'))
    } | Sort-Object Name)
    if ($nodes.Count -eq 0) { throw 'No Forge or NeoForge build targets found.' }
    $gradleOptions = @('--console=plain', "-Pcurseforge.releaseType=$ReleaseType")

    if ($DryRun) {
        Write-Host "== $modName ${version}: CurseForge dry run, no upload ==" -ForegroundColor Cyan
        & .\gradlew.bat @(@('publishAllVersions', '-Ppublish.dryRun=true') + $gradleOptions)
        if ($LASTEXITCODE -ne 0) { throw "Dry run failed (exit $LASTEXITCODE)." }
        Write-Host 'Dry run passed. Nothing was uploaded.' -ForegroundColor Green
        return
    }

    Write-Host "== Building $modName $version ==" -ForegroundColor Cyan
    $buildTasks = @($nodes | ForEach-Object { ':' + $_.Name + ':build' })
    & .\gradlew.bat @($buildTasks + $gradleOptions)
    if ($LASTEXITCODE -ne 0) { throw "Build failed (exit $LASTEXITCODE). No upload was attempted." }

    Write-Host "`nCurseForge project: $projectId; version: $version; channel: $ReleaseType" -ForegroundColor Yellow
    foreach ($node in $nodes) {
        $loader = $node.Name.Substring($node.Name.LastIndexOf('-') + 1)
        $nodeProps = Join-Path $node.FullName 'gradle.properties'
        $mcProperty = if ($loader -eq 'forge') { 'vers.mcVersion' } else { 'deps.minecraft' }
        $mc = Get-ProjectProperty $mcProperty $nodeProps
        $jar = Join-Path $node.FullName "build\libs\$modId-$loader-$version+$mc.jar"
        if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw "Missing default build JAR: $jar" }
        $artifact = Get-Item -LiteralPath $jar
        Write-Host ('  {0} ({1:N2} MiB)' -f $artifact.FullName, ($artifact.Length / 1MB))
    }

    if (-not $Yes) {
        $answer = Read-Host 'Upload these two built JARs to CurseForge now? [y/N]'
        if ($answer -notmatch '^(y|yes)$') {
            Write-Host 'Cancelled. Built JARs are retained; nothing was uploaded.'
            return
        }
    }

    & .\gradlew.bat @(@('publishAllVersions') + $gradleOptions)
    if ($LASTEXITCODE -ne 0) { throw "Publish failed (exit $LASTEXITCODE). Check the output before retrying; an earlier loader may already be uploaded." }
    Write-Host "Published $modName $version to CurseForge project $projectId." -ForegroundColor Green
}
finally {
    $env:JAVA_HOME = $previousJavaHome
    Pop-Location
}
