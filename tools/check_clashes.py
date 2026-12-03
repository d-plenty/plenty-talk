#!/usr/bin/env python3
"""Lists resources defined in more than one of app/, messages/, contacts/ with different content.
When two modules define the same name, only one survives in the built app, so a differing one breaks
the other module's screens. Launcher icons and app names are expected (Plenty Talk's are meant to win)."""
import os, re, sys, xml.etree.ElementTree as ET
from collections import defaultdict
EXPECTED = re.compile(r'^(ic_launcher.*|app_name|app_launcher_name|app_home_name)$')
defs = defaultdict(dict)  # (type, name, qualifier) -> {module: content}
for mod in ('app', 'messages', 'contacts'):
    res = os.path.join(mod, 'src', 'main', 'res')
    for d in os.listdir(res):
        if not os.path.isdir(os.path.join(res, d)): continue
        t, _, q = d.partition('-')
        for f in os.listdir(os.path.join(res, d)):
            p = os.path.join(res, d, f)
            if t == 'values':
                for el in ET.parse(p).getroot():
                    n = el.get('name')
                    if n is None: continue
                    typ = {'item': el.get('type', 'item'), 'declare-styleable': 'styleable'}.get(el.tag, el.tag)
                    if typ in ('string-array', 'integer-array'): typ = 'array'
                    defs[(typ, n, q)][mod] = ET.tostring(el).strip()
            else:
                defs[(t, f.rsplit('.', 1)[0], q)][mod] = open(p, 'rb').read()
bad = []
for (t, n, q), mods in sorted(defs.items()):
    if len(mods) > 1 and len(set(mods.values())) > 1 and not EXPECTED.match(n):
        bad.append(f'{t}/{n}{"-" + q if q else ""}: ' + ', '.join(mods))
print('\n'.join(bad) or 'no clashes')
sys.exit(1 if bad else 0)
