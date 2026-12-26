"""Shared registry resources; preserve unrelated translation lines verbatim."""
import json
from pathlib import Path

from city import RESOURCES, CATALOG

MESSAGES = {
    'tower': ('塔之镇贝瑞特', 'Belurat, Tower Settlement'),
    'tree': ('米凯拉的圣树', "Miquella’s Haligtree"),
    'border': ('遗迹所在区域超出世界边界。', 'This ruin lies beyond the world border.'),
    'unavailable': ('遗城维度未载入。', 'The destination dimension is unavailable.'),
    'blocked': ('落脚处受阻。', 'The landing is blocked.'),
    'boundary': ('已回到本座遗迹的安全地点。', 'You have returned to a safe place in this ruin.'),
    'unbound': ('机关未与这处遗迹连接。', 'This mechanism is not connected to this ruin.'),
    'lamps': ('仪典长烛  %s / 4', 'Candles lit  %s / 4'),
    'town_open': ('四烛长明，北阶已开启。', 'All four candles burn. The northern stair is open.'),
    'branches': ('东岭的黑棘仍缠着门扉。', 'Black thorns bind the gate. Seek their roots on the eastern ridge.'),
    'other_side': ('需从另一侧开启。', 'Open this from the other side.'),
    'guarded': ('守卫仍在。', 'The guard still stands.'),
    'rest': ('已记住「%s」　潜行使用可返回来处', 'Resting at %s. Sneak and use to return home.'),
    'empty': ('已取走藏物。', 'You have already claimed this cache.'),
    'found': ('取得遗城藏物。', 'You found a hidden cache.'),
    'burned': ('黑棘燃尽。外墙与舞台后的旧路已开启。', 'The thorns burn away. The outer wall and the passage behind the stage are open.'),
    'opened': ('机关已启动。', 'Mechanism activated.'),
    'already': ('机关已开启。', 'Already open.'),
    'outside': ('此处无法使用归乡罗盘。', 'You are outside the ruins.'),
    'recall': ('原地停留 5 秒返回来处。', 'Stand still for 5 seconds to return home.'),
    'cancelled': ('归乡已中断。', 'Return interrupted.'),
    'lift': ('升降梯正在运行。', 'The lift is moving.'),
}


def write_json(path, data):
    path.parent.mkdir(exist_ok=True, parents=True)
    text=json.dumps(data,indent=2,ensure_ascii=False)+'\n'
    if not path.exists() or path.read_text('utf8')!=text:path.write_text(text,encoding='utf8')


def append_lines(path, entries):
    # Keep existing escapes and formatting, including independent edits in this checkout.
    raw=path.read_text(encoding='utf8')
    original=json.loads(raw)
    lines=[]
    for line in raw.splitlines():
        key=line.split('"')[1] if '"' in line else None
        if key in entries and key in original:
            line='  '+json.dumps(key)+': '+json.dumps(entries[key],ensure_ascii=False)+(',' if line.endswith(',') else '')
        lines.append(line)
    extra={k:v for k,v in entries.items() if k not in original}
    if extra:
        lines[-2]=lines[-2]+','
        lines[-1:]=json.dumps(extra,indent=2,ensure_ascii=False).splitlines()[1:]
    text='\n'.join(lines)+'\n'
    assert json.loads(text)=={**original,**entries}
    if text!=raw:path.write_text(text,encoding='utf8')


def generate(cities):
    names=json.loads((Path(__file__).parents[1]/'mobs/guard_names.json').read_text('utf8'))
    for i,lang in enumerate(['zh_cn','en_us']):
        entries={f'block.elder_bosses.{k}':d[lang] for k,d in CATALOG.items()}
        entries.update(names[lang])
        entries['dimension.elder_bosses.enir_ilim']=('艾尼尔·伊利姆','Enir-Ilim')[i]
        entries['dimension.elder_bosses.haligtree']=('米凯拉的圣树',"Miquella’s Haligtree")[i]
        entries.update({'region.elder_bosses.'+k:v[i] for k,v in MESSAGES.items()})
        for city in cities:
            entries.update({'region.elder_bosses.site.'+k:v[i] for k,v in city.titles.items()})
        append_lines(RESOURCES/'assets/elder_bosses/lang'/(lang+'.json'),entries)

    for tagdir,loots in [('blocks','loot_tables'),('block','loot_table')]:
        groups={'mineable/pickaxe':[],'mineable/axe':[],'walls':[],'stairs':[],'slabs':[]}
        for key,info in CATALOG.items():
            if info['type']=='mechanism' or key=='thorn_lattice':continue
            name='elder_bosses:'+key
            groups['mineable/axe' if key=='haligtree_ashwood' else 'mineable/pickaxe'].append(name)
            group={'wall':'walls','stairs':'stairs','slab':'slabs'}.get(info['type'])
            if group:groups[group].append(name)
            item={'type':'minecraft:item','name':name}
            if info['type']=='slab':
                item['functions']=[{'function':'minecraft:set_count','count':2,'conditions':[{
                    'condition':'minecraft:block_state_property','block':name,'properties':{'type':'double'}}]}]
            write_json(RESOURCES/'data/elder_bosses'/loots/'blocks'/(key+'.json'),{
                'type':'minecraft:block','pools':[{'rolls':1,'entries':[item],
                'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
        for group,values in groups.items():
            path=RESOURCES/'data/minecraft/tags'/tagdir/(group+'.json')
            obj=json.loads(path.read_text('utf8')) if path.exists() else {'replace':False,'values':[]}
            obj['values']=list(dict.fromkeys(obj['values']+values))
            write_json(path,obj)


if __name__=='__main__':generate([])
