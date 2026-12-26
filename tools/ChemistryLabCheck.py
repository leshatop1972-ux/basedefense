"""Resource/profile consistency check (run from any directory with Python 3)."""
from pathlib import Path
import json
import re
root = Path(__file__).resolve().parents[1]
a = root / "src/main/resources/assets/basedefense"
d = root / "src/main/resources/data/basedefense"
data = (root / "src/main/java/com/lesha_top1972/basedefense/chemistry/LabData.java").read_text()
substances = re.findall(r'^\s*substance\("([^"]+)"', data, re.M)
sources = re.findall(r'^\s*source\("([^"]+)", LabEquipment.Kind.\w+, (.*)\);', data, re.M)
assert len(set(substances)) == len(substances)
assert len({name for name, _ in sources}) == len(sources)
for name, parts in sources:
    components = re.findall(r'"([^"]+)"', parts)
    assert 0 < len(components) < 12 and set(components) <= set(substances), name
for loc in ('ru_ru', 'en_us'):
    lang = json.loads((a / 'lang' / (loc + '.json')).read_text())
    for item in substances:
        assert 'item.basedefense.lab_' + item in lang, (loc, item)
    for name, _ in sources:
        assert 'screen.basedefense.chemistry.source.' + name in lang, (loc, name)
for item in substances + ['ground_sample']:
    model = json.loads((a / 'models/item' / ('lab_' + item + '.json')).read_text())
    for tex in model['textures'].values():
        assert (a / 'textures' / (tex.split(':')[1] + '.png')).is_file(), tex
for name in ('analyzer', 'mortar', 'filter', 'centrifuge', 'fractionator', 'reaction_bench'):
    block = 'lab_' + name
    states = json.loads((a / 'blockstates' / (block + '.json')).read_text())
    assert len(states['variants']) == 8
    for v in states['variants'].values():
        model = json.loads((a / 'models' / (v['model'].split(':')[1] + '.json')).read_text())
        for tex in model['textures'].values():
            assert (a / 'textures' / (tex.split(':')[1] + '.png')).is_file(), tex
        for e in model['elements']:
            assert all(0 <= x < y <= 16 for x, y in zip(e['from'], e['to']))
            assert all(0 <= n <= 16 for f in e['faces'].values() for n in f['uv'])
    recipe = json.loads((d / 'recipes' / (block + '.json')).read_text())
    assert len(set(map(len, recipe['pattern']))) == 1
    assert set(''.join(recipe['pattern']).replace(' ', '')) == set(recipe['key'])
    assert recipe['result']['item'] == 'basedefense:' + block
    assert (d / 'loot_tables/blocks' / (block + '.json')).exists()
    assert (a / 'sounds/chemistry' / (block + '.ogg')).is_file()
print(f"OK: {len(substances)} laboratory items, {len(sources)} source profiles, 6 machines")

# Apertures in the six device menus must accommodate every recipe result, including returned containers.
# Raw powders and vanilla produce do not add a chemical sample container, so the +1 is a conservative bound.
layout = (root / "src/main/java/com/lesha_top1972/basedefense/chemistry/LabLayout.java").read_text()
capacities = {}
for name, args in re.findall(r'private static final Layout (\w+)=new Layout\(points\([^)]*\),(points\([^)]*\)|grid\([^)]*\)),', layout):
    values = list(map(int, re.findall(r'\d+', args)))
    capacities[name] = values[2] * values[3] if args.startswith("grid") else len(values)//2
assert capacities == {'ANALYZER':1,'MORTAR':1,'FILTER':6,'CENTRIFUGE':8,'FRACTIONATOR':9,'REACTION':1}
for name, kind, parts in re.findall(r'^\s*source\("([^"]+)", LabEquipment.Kind\.(\w+), (.*)\);', data, re.M):
    assert len(re.findall(r'"([^"]+)"',parts))+1 <= capacities[kind], (name,kind)
journal = (root / "src/client/java/com/lesha_top1972/basedefense/client/chemistry/ChemistryJournalScreen.java").read_text()
assert '"sources","substances","reactions","equipment"' in journal
assert 'source.components().contains(id)' in journal and 'analyses.contains(source.id())' in journal
assert 'sample.measure()' not in journal and '.researcher()' not in journal
print("OK: device slot capacities and catalog reverse links")
