const fs = require('node:fs'), path = require('node:path'), crypto = require('node:crypto');
const assert = require('node:assert/strict');
const root = path.resolve(__dirname, '../../..');
const read = file => JSON.parse(fs.readFileSync(path.join(root, file), 'utf8'));
function validate() {
    const manifest = read('tools/malenia-source/current_assets.json');
    let checks = 0;
    const check = (value, message) => { checks++; assert(value, message); };
    for (const file of manifest.files) {
        const target = path.resolve(root, file.runtime);
        check(!path.relative(root, target).startsWith('..'), 'Resource outside workspace');
        check(crypto.createHash('sha256').update(fs.readFileSync(target)).digest('hex') === file.sha256, 'Resource differs: ' + file.runtime);
    }
    const assets = 'src/main/resources/assets/elder_bosses/';
    for (const summary of manifest.models) {
        const model = read(assets + 'geo/malenia/' + summary.phase + '.geo.json')['minecraft:geometry'][0];
        const names = new Set(model.bones.map(bone => bone.name));
        check(names.size === model.bones.length && model.bones.length === summary.bones, 'Bone census differs');
        check(model.bones.reduce((n,b) => n + (b.cubes || []).length, 0) === summary.cubes, 'Cube census differs');
        for (let i = 0; i < 337; i++) check(names.has('frame_' + String(i).padStart(3,'0')), 'Missing source joint ' + i);
        const atlas = fs.readFileSync(path.join(root, assets, 'textures/entity/malenia/' + summary.phase + '.png'));
        check(atlas.readUInt32BE(16) === model.description.texture_width && atlas.readUInt32BE(20) === model.description.texture_height, 'Atlas size differs');
    }
    check(!fs.existsSync(path.join(root, assets, 'animations/malenia/malenia.animation.json')), 'Hand-authored animation is still in runtime');
    return {status:'source_asset_contracts_passed', checks, source_bones:manifest.source_bones,
        live_tae_clips:manifest.live_tae_clips, live_pose_banks:manifest.live_pose_banks, world_tested:false};
}
module.exports = {validate};
if (require.main === module) console.log(JSON.stringify(validate(), null, 2));
