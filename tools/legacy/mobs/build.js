'use strict';

// node tools/legacy/mobs/build.js [id...]
const fs = require('node:fs');
const path = require('node:path');
const {rig} = require('./rig');
const artists = {...require('./tower'),...require('./tree'),...require('./crawlers'),...require('./wings')};
const assets = path.resolve(__dirname,'../../../src/main/resources/assets/elder_bosses');

function write(file,data) {
    fs.mkdirSync(path.dirname(file),{recursive:true});
    const bytes = Buffer.isBuffer(data) ? data : Buffer.from(JSON.stringify(data)+'\n');
    if (!fs.existsSync(file) || !fs.readFileSync(file).equals(bytes)) fs.writeFileSync(file,bytes);
}

function model(id) {
    const m = rig(id);
    artists[id](m);
    return m.finish();
}

if (require.main===module) {
    const args = process.argv.slice(2);
    for (const id of args.length ? args : Object.keys(artists)) {
        const {project,geo,library,image} = model(id);
        write(path.join(__dirname,'blockbench',id+'.bbmodel'),project);
        write(path.join(assets,'geo/region',id+'.geo.json'),geo);
        write(path.join(assets,'animations/region',id+'.animation.json'),library);
        write(path.join(assets,'textures/entity/region',id+'.png'),image);
        console.log(id,project.resolution.width+'px',project.elements.length+' cubes',
            project.groups.length+' bones',project.animations.length+' actions');
    }
}
module.exports = {model,assets};
