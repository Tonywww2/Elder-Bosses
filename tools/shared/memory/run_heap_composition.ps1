param(
    [Parameter(Mandatory=$true)][string[]]$Dumps,
    [string]$MatHome='.workspace-tools/mat/mat',
    [string]$Jdk='C:/Program Files/Java/graalvm-jdk-21.0.5+9.1',
    [string]$Profile='v2'
)
$ErrorActionPreference='Stop'
$matRoot=(Resolve-Path $MatHome).Path
$work=Join-Path (Get-Location) "build/memory-client/mat-plugin-$Profile"
New-Item -ItemType Directory -Force "$work/classes", "$work/META-INF", "$work/config/org.eclipse.equinox.simpleconfigurator" | Out-Null
& "$Jdk/bin/javac.exe" -cp "$matRoot/plugins/*" -d "$work/classes" tools/shared/memory/HeapCompositionReport.java
if($LASTEXITCODE -ne 0){throw 'MAT report compilation failed'}
@'
Manifest-Version: 1.0
Bundle-ManifestVersion: 2
Bundle-Name: Elder Bosses Heap Composition Report
Bundle-SymbolicName: elder.memory.report;singleton:=true
Bundle-Version: 1.0.1
Require-Bundle: org.eclipse.equinox.app,org.eclipse.mat.api,org.eclipse.mat.report,org.eclipse.mat.parser
Bundle-RequiredExecutionEnvironment: JavaSE-21

'@ | Set-Content -Encoding ascii "$work/META-INF/MANIFEST.MF"
@'
<?xml version="1.0" encoding="UTF-8"?>
<?eclipse version="3.4"?>
<plugin><extension point="org.eclipse.core.runtime.applications" id="composition"><application><run class="elder.memory.mat.HeapCompositionReport"/></application></extension></plugin>
'@ | Set-Content -Encoding utf8 "$work/plugin.xml"
$bundle=Join-Path $work 'elder.memory.report_1.0.1.jar'
& "$Jdk/bin/jar.exe" cfm $bundle "$work/META-INF/MANIFEST.MF" -C "$work/classes" . -C $work plugin.xml
if($LASTEXITCODE -ne 0){throw 'MAT report packaging failed'}
Copy-Item -LiteralPath "$matRoot/configuration/config.ini" -Destination "$work/config/config.ini"
$bundles=Get-Content "$matRoot/configuration/org.eclipse.equinox.simpleconfigurator/bundles.info" | Where-Object {$_ -notmatch '^elder.memory.report,'}
$bundles+=('elder.memory.report,1.0.1,'+([System.Uri]$bundle).AbsoluteUri+',4,false')
$bundles | Set-Content -Encoding utf8 "$work/config/org.eclipse.equinox.simpleconfigurator/bundles.info"
$resolvedDumps=@($Dumps | ForEach-Object {(Resolve-Path -LiteralPath $_).Path})
$launcher=(Get-ChildItem "$matRoot/plugins/org.eclipse.equinox.launcher_*.jar").FullName
& "$Jdk/bin/java.exe" -Xmx6g -jar $launcher -configuration "$work/config" -consoleLog -nosplash -application elder.memory.report.composition @resolvedDumps
if($LASTEXITCODE -ne 0){throw 'MAT composition analysis failed'}
