param([string]$GameDir = 'F:\SteamLibrary\steamapps\common\ELDEN RING\Game')
$ErrorActionPreference = 'Stop'
$taskRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
# Keep the native game archives read-only; all extracted inputs stay outside runtime resources.
& (Join-Path $taskRoot 'tools/consort/scripts/extract_source_dependencies.ps1') `
    -GameDir $GameDir -OutputDirectory 'docs/assets/reference/elden_ring/putrescent_knight' `
    -Paths @(
        '/chr/c5020.anibnd.dcx',
        '/chr/c5020_div00.anibnd.dcx',
        '/chr/c5020_div01.anibnd.dcx',
        '/chr/c5020.chrbnd.dcx',
        '/chr/c5020.behbnd.dcx'
    )
