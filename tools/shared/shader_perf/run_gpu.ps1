param(
    [string]$OutputDirectory = 'build/shader-perf/benchmark',
    [string]$ReferenceDirectory = '',
    [switch]$GreatRuneEnergyOnly,
    [switch]$AeoniaOnly,
    [ValidateRange(24,1536)][int]$Samples = 96
)
$ErrorActionPreference = 'Stop'
$taskProjectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$taskOutputPath = [IO.Path]::GetFullPath((Join-Path $taskProjectRoot $OutputDirectory))
if (-not $taskOutputPath.StartsWith($taskProjectRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Benchmark output must stay inside the project'
}
$taskJava = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { (Get-Command java).Source }
$taskJavac = Join-Path (Split-Path $taskJava) 'javac.exe'
Push-Location -LiteralPath $taskProjectRoot
try {
    & .\gradlew.bat -I tools/shared/check_classpath.init.gradle :1.21.1-neoforge:writeCheckClasspath --offline --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Cannot resolve existing benchmark dependencies' }
    $taskRuntime = (Get-Content versions/1.21.1-neoforge/build/checks/runtime-classpath.txt -Raw).Trim().Split(';')
    $taskLibraries = @($taskRuntime | Where-Object { $_ -match '\\org.lwjgl\\|\\com.google.code.gson\\|\\org.joml\\' })
    foreach ($taskLibrary in @($taskLibraries | Where-Object { $_ -match '\\lwjgl(?:-glfw|-opengl)?\\' })) {
        $taskVersionFolder = Split-Path (Split-Path $taskLibrary)
        $taskLibraries += Get-ChildItem -LiteralPath $taskVersionFolder -Recurse -Filter '*natives-windows.jar' | ForEach-Object { $_.FullName }
    }
    $taskClasspath = ($taskLibraries | Select-Object -Unique) -join ';'
    $taskClasses = Join-Path $taskProjectRoot 'build/shader-perf/classes'
    New-Item -ItemType Directory -Path $taskClasses -Force | Out-Null
    & $taskJavac -cp $taskClasspath -d $taskClasses tools/shared/shader_perf/ShaderGpuBenchmark.java src/main/java/com/tonywww/elder_bosses/client/vfx/GreatRuneEnergyMesh.java
    if ($LASTEXITCODE -ne 0) { throw 'GPU benchmark compilation failed' }
    $taskArguments = @('--enable-native-access=ALL-UNNAMED', '-cp', ($taskClasses + ';' + $taskClasspath), 'ShaderGpuBenchmark', $taskOutputPath)
    if ($ReferenceDirectory) { $taskArguments += [IO.Path]::GetFullPath((Join-Path $taskProjectRoot $ReferenceDirectory)) }
    if ($GreatRuneEnergyOnly) { $taskArguments += '--great-rune-energy' }
    if ($AeoniaOnly) { $taskArguments += '--aeonia' }
    if ($Samples % 24 -ne 0) { throw 'Samples must be a multiple of 24' }
    $taskArguments += "--samples=$Samples"
    & $taskJava @taskArguments
    if ($LASTEXITCODE -ne 0) { throw 'GPU benchmark failed' }
} finally {
    Pop-Location
}
