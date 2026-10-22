"""Paint and save current source-rig appearances through the running Blockbench MCP.

Run bind_models.py first when geometry changes. This opens fresh editable projects
and overwrites only generated textures and .bbmodel files in this workspace.
The original-rig geometry remains the runtime authority, avoiding exporter rounding.
"""
from __future__ import annotations

import argparse
import base64
import json
import re
import urllib.request
from pathlib import Path

WORK = Path(__file__).resolve().parents[1]


class Blockbench:
    def __init__(self, endpoint):
        self.endpoint = endpoint
        self.session = None
        self.sequence = 0
        self.request('initialize', {
            'protocolVersion': '2024-11-05', 'capabilities': {},
            'clientInfo': {'name': 'elder-bosses-appearance', 'version': '1.0'},
        })
        self.request('notifications/initialized', {}, notification=True)
        listing = self.request('tools/list', {})
        names = {tool['name'] for tool in listing['tools']}
        self.tools = names
        required = {'create_project', 'risky_eval'}
        if not required.issubset(names):
            raise RuntimeError(f'Missing Blockbench tools: {sorted(required - names)}')

    def request(self, method, params, notification=False):
        self.sequence += 1
        payload = {'jsonrpc': '2.0', 'method': method, 'params': params}
        if not notification:
            payload['id'] = self.sequence
        headers = {'Content-Type': 'application/json', 'Accept': 'application/json, text/event-stream'}
        if self.session:
            headers['Mcp-Session-Id'] = self.session
        request = urllib.request.Request(self.endpoint, json.dumps(payload).encode(), headers)
        with urllib.request.urlopen(request, timeout=120) as response:
            self.session = response.headers.get('Mcp-Session-Id', self.session)
            body = response.read().decode('utf-8')
            if not body:
                return {}
            if 'text/event-stream' in response.headers.get('Content-Type', ''):
                messages = [json.loads(line[5:].strip()) for line in body.splitlines() if line.startswith('data:')]
                result = next(item for item in messages if item.get('id') == self.sequence)
            else:
                result = json.loads(body)
        if 'error' in result:
            raise RuntimeError(result['error'])
        return result.get('result', {})

    def call(self, tool_name, **arguments):
        result = self.request('tools/call', {'name': tool_name, 'arguments': arguments})
        if result.get('isError'):
            raise RuntimeError(result.get('content'))
        values = []
        for item in result.get('content', []):
            if item.get('type') != 'text':
                continue
            try:
                value = json.loads(item['text'])
            except ValueError:
                value = item['text']
            if isinstance(value, dict) and (value.get('error') or value.get('success') is False):
                raise RuntimeError(value)
            values.append(value)
        return values


def build(client, phase):
    layout = json.loads((WORK / 'appearance' / f'{phase}.atlas.json').read_text())
    geometry = json.loads((WORK / 'geo' / f'{phase}.geo.json').read_text())['minecraft:geometry'][0]
    bones = geometry['bones']
    cube_count = sum(len(bone.get('cubes', [])) for bone in bones)
    title = 'Malenia - refined source rig - Phase ' + ('2' if phase.endswith('two') else '1')
    native_import = 'from_geo_json' in client.tools
    client.call('create_project', name=title, format='geckolib_model' if native_import else 'bedrock')
    if 'from_geo_json' in client.tools:
        client.call('from_geo_json', geojson=(WORK / 'geo' / f'{phase}.geo.json').as_posix())
    else:
        document = (WORK / 'geo' / f'{phase}.geo.json').read_text(encoding='utf-8')
        client.call('risky_eval', code='(async()=>{'
                    'if(!Formats.geckolib_model)throw new Error("GeckoLib format unavailable");'
                    'Undo.initEdit({outliner:true,elements:[],textures:[]});'
                    'await Codecs.bedrock.parse(' + document + ',null,{switch_to_existing_tab:false});Formats.geckolib_model.select();'
                    'Canvas.updateAllBones();'
                    'Undo.finishEdit("Import source rig appearance");'
                    'return {bones:Group.all.length,cubes:Cube.all.length};})()')
    paint = (WORK / 'scripts/paint_appearance.js').read_text(encoding='utf-8')
    # MCP eval's sandbox rejects comments; this painter has no comment-like strings.
    paint = re.sub(r'/\*[\s\S]*?\*/|//[^\n]*', '', paint)
    code = '(()=>{' + paint + '\nconst layout=' + json.dumps(layout, separators=(',', ':')) + ';'
    code += f'if(Group.all.length!=={len(bones)}||Cube.all.length!=={cube_count})throw new Error("Incomplete geometry import");'
    code += 'const png=paintMaleniaAtlas(layout);Undo.initEdit({textures:[],selected_texture:true});'
    code += 'const texture=new Texture({name:' + json.dumps(phase + '.png') + ',width:512,height:512}).fromDataURL(png).add(false);'
    code += 'texture.apply(true);Undo.finishEdit("Paint source rig appearance");Canvas.updateAll();'
    code += 'return {png,project_uuid:Project.uuid,cubes:Cube.all.length};})()'
    result = next(value for value in client.call('risky_eval', code=code)
                  if isinstance(value, dict) and 'png' in value)
    (WORK / 'textures').mkdir(exist_ok=True)
    (WORK / 'textures' / f'{phase}.png').write_bytes(base64.b64decode(result.pop('png').split(',', 1)[1]))
    if 'geckolib_set_project_settings' in client.tools:
        client.call('geckolib_set_project_settings', modid='elder_bosses', model_type='Entity', model_identifier='elder_bosses.' + phase)
    else:
        client.call('risky_eval', code='(()=>{Project.geckolib_modid="elder_bosses";'
                    'Project.geckolib_model_type="Entity";Project.model_identifier='
                    + json.dumps('elder_bosses.' + phase) + ';return {format:Format.id};})()')
    validation = client.call('geckolib_validate_model', include_animations=False) if 'geckolib_validate_model' in client.tools else []
    if any(isinstance(value, dict) and (value.get('valid') is False or value.get('errors')) for value in validation):
        raise RuntimeError(validation)
    (WORK / 'blockbench').mkdir(exist_ok=True)
    project_path = WORK / 'blockbench' / f'{phase}.bbmodel'
    if 'export_model' in client.tools:
        client.call('export_model', codec_id='project', path=project_path.as_posix(), overwrite=True, max_content_length=0)
    else:
        compiled = next(value['document'] for value in client.call('risky_eval', code='(()=>({document:Codecs.project.compile()}))()')
                        if isinstance(value, dict) and 'document' in value)
        saved = json.loads(compiled) if isinstance(compiled, str) else compiled
        if saved['meta']['model_format'] != 'geckolib_model' or len(saved['elements']) != cube_count:
            raise RuntimeError('Incomplete native Blockbench project export')
        project_path.write_text(json.dumps(saved, ensure_ascii=False, indent=2), encoding='utf-8')
    if not project_path.is_file():
        raise RuntimeError(f'Blockbench did not save {project_path}')
    client.call('risky_eval', code='(()=>{Project.save_path=' + json.dumps(project_path.as_posix())
                + ';Project.saved=true;return {project:Project.name};})()')
    print(json.dumps({'phase': phase, **result}, ensure_ascii=False))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--endpoint', default='http://localhost:3000/bb-mcp')
    parser.add_argument('--phase', choices=['malenia', 'malenia_phase_two'], help='Default: regenerate both phases')
    args = parser.parse_args()
    client = Blockbench(args.endpoint)
    for phase in [args.phase] if args.phase else ['malenia', 'malenia_phase_two']:
        build(client, phase)
