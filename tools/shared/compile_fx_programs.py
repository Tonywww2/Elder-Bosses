"""Split the unchanged FXR evidence into independently loadable runtime programs."""
import hashlib
import json
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
BASE=ROOT/'src/main/resources/assets/elder_bosses/boss/promised_consort'
def main():
    source=BASE/'source_fxr_contracts.json';raw=source.read_bytes();document=json.loads(raw)
    assert document['schema_version']==2
    folder=BASE/'fxr';folder.mkdir(parents=True,exist_ok=True);rows=[]
    for effect in document['effects']:
        if effect['id']==214:continue # Existing runtime exclusion is preserved.
        name=str(effect['id'])+'.json';encoded=json.dumps(effect,ensure_ascii=True,separators=(',',':')).encode()
        assert json.loads(encoded)==effect
        target=folder/name
        if not target.exists() or target.read_bytes()!=encoded:target.write_bytes(encoded)
        rows.append({'id':effect['id'],'file':name,'bytes':len(encoded),'sha256':hashlib.sha256(encoded).hexdigest()})
    index={'schema_version':2,'source_sha256':hashlib.sha256(raw).hexdigest(),'effects':rows}
    (folder/'index.json').write_text(json.dumps(index,indent=2),encoding='utf-8')
    print('Split',len(rows),'FXR programs; original evidence unchanged')
if __name__=='__main__':main()
