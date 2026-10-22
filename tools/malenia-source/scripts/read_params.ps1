$ErrorActionPreference = 'Stop'
$projectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\..'))
$toolRoot = Join-Path $projectRoot '.workspace-tools/source-analysis'
# These are full regulation tables, extracted previously from the same local game.
$sourceRoot = Join-Path $projectRoot 'docs/assets/reference/elden_ring/promised_consort_radahn/dependencies/params'
$outputRoot = Join-Path $projectRoot 'docs/assets/reference/elden_ring/malenia/dependencies/params'
[void][IO.Directory]::CreateDirectory($outputRoot)
[void][Reflection.Assembly]::LoadFrom((Join-Path $toolRoot 'soulsformats.dll'))
$definitions = [ordered]@{'BehaviorParam'='BehaviorParam'; 'AtkParam_Npc'='AtkParam'; 'Bullet'='BulletParam'; 'SpEffectParam'='SpEffect'; 'ThrowParam'='ThrowParam'; 'NpcAiActionParam'='NpcAiActionParam'; 'NpcParam'='NpcParam'}
$result = [ordered]@{ Source='Original full regulation binaries, selected c2120 rows'; Params=[ordered]@{} }
foreach($name in $definitions.Keys) {
    $path = Join-Path $sourceRoot ($name+'.param')
    $param = [SoulsFormats.PARAM]::Read($path)
    $definitionPath = if($name -eq 'SpEffectParam') { Join-Path $toolRoot 'SpEffect.readonly.xml' } else { Join-Path $toolRoot ('paramdex/defs/'+$definitions[$name]+'.xml') }
    $definition = [SoulsFormats.PARAMDEF]::XmlDeserialize($definitionPath)
    if(!$param.ApplyParamdefCarefully($definition)) { throw ('Parameter definition mismatch: '+$name) }
    $rows = foreach($row in $param.Rows) {
        $id=$row.ID
        $keep = switch($name) {
            'BehaviorParam' { $id -ge 221200000 -and $id -lt 221300000 }
            'AtkParam_Npc' { $id -ge 2120000 -and $id -lt 2121000 }
            'Bullet' { $id -ge 2120000 -and $id -lt 2121000 }
            'SpEffectParam' { ($id -ge 18000 -and $id -lt 18500) -or $id -in @(30,150,5030,5031,5025,5026,5028,16030) }
            'NpcParam' { $id -ge 21200000 -and $id -lt 21210000 }
            'ThrowParam' { $true }
            'NpcAiActionParam' { $true }
        }
        if(!$keep) { continue }
        $cells=[ordered]@{}
        foreach($cell in $row.Cells) { if($cell.Def.DisplayType.ToString() -ne 'dummy8') { $cells[$cell.Def.InternalName]=$cell.Value } }
        [pscustomobject]@{ ID=$id; SourceName=$row.Name; Cells=$cells }
    }
    $result.Params[$name] = @{SHA256=(Get-FileHash -LiteralPath $path).Hash; Rows=@($rows)}
    Write-Output ($name+': '+@($rows).Count+' selected rows')
}
$result | ConvertTo-Json -Depth 9 | Set-Content -LiteralPath (Join-Path $outputRoot 'c2120_param_report.json') -Encoding UTF8
