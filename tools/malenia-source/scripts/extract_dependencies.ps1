param([string]$GameDir = 'F:\SteamLibrary\steamapps\common\ELDEN RING\Game')
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\..'))
& (Join-Path $root 'tools\consort\scripts\extract_source_dependencies.ps1') -GameDir $GameDir -OutputDirectory 'docs\assets\reference\elden_ring\malenia\dependencies' -Paths @(
    '/action/script/c2120.hks',
    '/chr/c2120.behbnd.dcx',
    '/script/212000_battle.luabnd.dcx',
    '/sfx/sfxbnd_c2120.ffxbnd.dcx'
)
