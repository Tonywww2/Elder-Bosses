/* Fallback when Blockbench MCP is unavailable. Requires @napi-rs/canvas and an
 * existing native .bbmodel for each phase. Bone topology must remain unchanged.
 * Usage: node paint_appearance_offline.cjs <canvas-module-path>
 */
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const {randomUUID} = require('node:crypto');
const {createCanvas} = require(process.argv[2] || '@napi-rs/canvas');
const work = path.resolve(__dirname, '..');
global.document = {createElement(type) {
    if (type !== 'canvas') throw new Error(`Unsupported element: ${type}`);
    return createCanvas(512, 512);
}};
vm.runInThisContext(fs.readFileSync(path.join(__dirname, 'paint_appearance.js'), 'utf8'));
const read = file => JSON.parse(fs.readFileSync(file, 'utf8'));
const near = (a, b) => a.length === b.length && a.every((v, i) => Math.abs(v - b[i]) < 0.000011);

for (const phase of ['malenia', 'malenia_phase_two']) {
    const geo = read(path.join(work, 'geo', `${phase}.geo.json`))['minecraft:geometry'][0];
    const file = path.join(work, 'blockbench', `${phase}.bbmodel`);
    const project = read(file);
    const groups = new Map(project.groups.map(g => [g.name, g]));
    if (groups.size !== geo.bones.length) throw new Error(`${phase}: bone count changed; import in Blockbench`);
    const outlinerParents = new Map();
    function inspect(nodes, parent) {
        for (const node of nodes) if (typeof node !== 'string') {
            outlinerParents.set(node.uuid, parent);
            inspect(node.children, node.uuid);
        }
    }
    inspect(project.outliner, undefined);
    const elements = [], children = new Map();
    for (const bone of geo.bones) {
        const group = groups.get(bone.name);
        const pivot = bone.pivot || [0, 0, 0], rot = bone.rotation || [0, 0, 0];
        if (!group || !near(group.origin, [-pivot[0], pivot[1], pivot[2]]) ||
            !near(group.rotation || [0, 0, 0], [-rot[0], -rot[1], rot[2]]) ||
            outlinerParents.get(group.uuid) !== groups.get(bone.parent)?.uuid) {
            throw new Error(`${phase}/${bone.name}: bone binding changed; import in Blockbench`);
        }
        const ids = [];
        for (const cube of bone.cubes || []) {
            const [x, y, z] = cube.origin, [w, h, d] = cube.size;
            const p = cube.pivot || [0, 0, 0], r = cube.rotation || [0, 0, 0];
            const faces = {};
            for (const [face, mapping] of Object.entries(cube.uv)) {
                const [u, v] = mapping.uv, [uw, vh] = mapping.uv_size;
                faces[face] = {uv: face === 'up' || face === 'down'
                    ? [u + uw, v + vh, u, v] : [u, v, u + uw, v + vh], texture: 0};
            }
            const element = {
                name: bone.name, box_uv: false, render_order: 'default', locked: false,
                export: true, scope: 0, allow_mirror_modeling: true,
                from: [-x-w, y, z], to: [-x, y+h, z+d], autouv: 0, color: 3,
                rotation: [-r[0], -r[1], r[2]], origin: [-p[0], p[1], p[2]],
                faces, type: 'cube', uuid: randomUUID()
            };
            if (cube.inflate !== undefined) element.inflate = cube.inflate;
            elements.push(element); ids.push(element.uuid);
        }
        children.set(group.uuid, ids);
    }
    function replace(nodes) {
        return nodes.filter(n => typeof n !== 'string').map(node => ({...node,
            children: [...replace(node.children), ...children.get(node.uuid)]}));
    }
    const source = paintMaleniaAtlas(read(path.join(work, 'appearance', `${phase}.atlas.json`)));
    const png = Buffer.from(source.split(',')[1], 'base64');
    project.elements = elements;
    project.outliner = replace(project.outliner);
    if (project.textures.length !== 1) throw new Error(`${phase}: expected one atlas`);
    Object.assign(project.textures[0], {source, width: 512, height: 512, uv_width: 512, uv_height: 512});
    fs.writeFileSync(path.join(work, 'textures', `${phase}.png`), png);
    fs.writeFileSync(file, JSON.stringify(project));
    console.log(`${phase}: ${elements.length} cubes; ${png.length} PNG bytes; preserved ${groups.size} groups`);
}
