# Read only the flower material from the existing, untouched c2120 extraction.
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$reference=Join-Path $root 'docs/assets/reference/elden_ring/malenia'
$output=Join-Path $reference 'aeonia'
[void][IO.Directory]::CreateDirectory($output)
[void][Reflection.Assembly]::LoadFrom((Join-Path $root '.workspace-tools/source-analysis/soulsformats.dll'))
$path=Join-Path $reference 'expanded/c2120.chrbnd/c2120.flver'
$model=[SoulsFormats.FLVER2]::Read($path)
function Vector($value) {return @([double]$value.X,[double]$value.Y,[double]$value.Z)}
$meshes=for($i=0;$i -lt $model.Meshes.Count;$i++) {
    $mesh=$model.Meshes[$i];$material=$model.Materials[$mesh.MaterialIndex]
    if($material.Name -ne 'c2120_Arts_Petal') {continue}
    $vertices=foreach($vertex in $mesh.Vertices) {
        [ordered]@{position=(Vector $vertex.Position);normal=(Vector $vertex.Normal);
            uv=@([double]$vertex.UVs[0].X,[double]$vertex.UVs[0].Y);
            bones=@(0..3 | ForEach-Object {[int]$vertex.BoneIndices[$_]});
            weights=@(0..3 | ForEach-Object {[double]$vertex.BoneWeights[$_]})}
    }
    [ordered]@{index=$i;material=$material.Name;matxml=$material.MTD;bone_palette=@($mesh.BoneIndices);
        vertices=@($vertices);indices=@($mesh.FaceSets[0].Triangulate($true,$false));
        face_sets=@($mesh.FaceSets | ForEach-Object {[ordered]@{flags=$_.Flags.ToString();indices=$_.Indices.Count}})}
}
if(@($meshes).Count -ne 1) {throw 'Expected the unique c2120_Arts_Petal mesh'}
$bones=for($i=0;$i -lt $model.Bones.Count;$i++) {
    $bone=$model.Bones[$i]
    [ordered]@{index=$i;name=$bone.Name;parent=[int]$bone.ParentIndex;translation=(Vector $bone.Translation);
        rotation=(Vector $bone.Rotation);scale=(Vector $bone.Scale)}
}
$textures=foreach($quality in @('h','l')) {
    $tpfPath=Join-Path $reference "expanded/c2120_$quality.texbnd/c2120_$quality.tpf"
    $tpf=[SoulsFormats.TPF]::Read($tpfPath)
    foreach($texture in $tpf.Textures) {
        if($texture.Name -notmatch 'petal|arts') {continue}
        $file="$($texture.Name)_$quality.dds"
        [IO.File]::WriteAllBytes((Join-Path $output $file),$texture.Bytes)
        [ordered]@{name=$texture.Name;quality=$quality;file=$file;format=$texture.Format;
            tpf_sha256=(Get-FileHash -LiteralPath $tpfPath).Hash;sha256=(Get-FileHash -LiteralPath (Join-Path $output $file)).Hash}
    }
}
$document=[ordered]@{schema_version=1;source='expanded/c2120.chrbnd/c2120.flver';
    sha256=(Get-FileHash -LiteralPath $path).Hash;bones=@($bones);meshes=@($meshes);textures=@($textures)}
[IO.File]::WriteAllText((Join-Path $output 'source_flower.json'),($document | ConvertTo-Json -Depth 12 -Compress),[Text.UTF8Encoding]::new($false))
Write-Output "Extracted c2120_Arts_Petal: $(@($meshes)[0].vertices.Count) vertices; $(@($textures).Count) petal texture references."
