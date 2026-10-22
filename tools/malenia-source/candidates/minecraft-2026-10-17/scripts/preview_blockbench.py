"""Capture the editable bind pose through MCP. Runtime poses are checked in GeckoLib."""
import base64
import json
import sys
from pathlib import Path
OUT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(OUT.parents[1] / 'scripts'))
from blockbench_appearance import Blockbench
client = Blockbench('http://localhost:3000/bb-mcp')
client.call('risky_eval', code='(()=>{window.maleniaCandidatePreview=new Preview({id:"malenia-candidate-review",offscreen:true});const v=window.maleniaCandidatePreview;v.setProjectionMode(true);v.resize(1200,1000);return {width:v.width,height:v.height};})()')
try:
    for phase,number in [('malenia',1),('malenia_phase_two',2)]:
        code='(()=>{const p=ModelProject.all.find(p=>p.name==="Malenia - MC candidate 2026-10-17 - Phase '+str(number)+'");p.select();Modes.options.edit.select();Animator.showDefaultPose();if(Animation.all.length){Undo.initEdit({animations:Animation.all.slice()});Animation.all.splice(0);Undo.finishEdit("Keep candidate as editable appearance only");}return {document:Codecs.project.compile()};})()'
        saved=next(v['document'] for v in client.call('risky_eval',code=code) if isinstance(v,dict) and 'document' in v)
        doc=json.loads(saved) if isinstance(saved,str) else saved
        (OUT/'blockbench'/f'{phase}.bbmodel').write_text(json.dumps(doc,ensure_ascii=False),encoding='utf-8')
        for label,pos in [('front',[0,24,-105]),('angle',[64,42,-90]),('back',[0,24,108])]:
            code='(()=>{const v=window.maleniaCandidatePreview;v.camera.position.set('+','.join(map(str,pos))+');v.controls.target.set(7,21,0);v.camera.zoom=(v.camera.top-v.camera.bottom)/68;v.camera.updateProjectionMatrix();v.controls.update();return new Promise(resolve=>v.screenshot({crop:false},png=>resolve({png})));})()'
            url=next(v['png'] for v in client.call('risky_eval',code=code) if isinstance(v,dict) and 'png' in v)
            (OUT/'previews'/f'{phase}-blockbench-{label}.png').write_bytes(base64.b64decode(url.split(',',1)[1]))
        client.call('risky_eval',code='(()=>{Project.save_path='+json.dumps((OUT/'blockbench'/f'{phase}.bbmodel').as_posix())+';Project.saved=true;return true;})()')
        preview_clip=OUT/'blockbench'/f'{phase}.preview.animation.json'
        if preview_clip.is_file():preview_clip.unlink()
        print(phase+': editable appearance saved; front, angle, back views captured')
finally:
    client.call('risky_eval',code='(()=>{const v=window.maleniaCandidatePreview;v.renderer.dispose();v.renderer.forceContextLoss();v.node.remove();delete window.maleniaCandidatePreview;return true;})()')
client.call('risky_eval',code='(()=>{ModelProject.all.find(p=>p.name==="Malenia - MC candidate 2026-10-17 - Phase 1").select();Modes.options.edit.select();Animator.showDefaultPose();const v=Preview.selected;v.setProjectionMode(true);v.camera.position.set(58,38,-90);v.controls.target.set(7,21,0);v.camera.zoom=(v.camera.top-v.camera.bottom)/68;v.camera.updateProjectionMatrix();v.controls.update();return {project:Project.name};})()')
