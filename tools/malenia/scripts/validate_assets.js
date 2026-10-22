let path = require("node:path");
let root = path.resolve(__dirname, "..");
let inputOnly = JSON.parse(require('node:fs').readFileSync(path.join(root,'current_assets.json'),'utf8')).role === 'binding_input_only';
console.log(JSON.stringify(inputOnly
    ? require('../../malenia-source/scripts/validate_assets.js').validate()
    : require("../../shared/current_assets.js").validate(root, {writeReport: !process.argv.includes("--authoring-only")}), null, 2));
