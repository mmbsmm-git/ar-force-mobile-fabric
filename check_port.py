#!/usr/bin/env python3
"""Fabric 移植版静态自检：残留依赖、mixin 配置、配置字段、括号平衡。
用法: python3 check_port.py
"""
import os, re, json, sys

J = 'src/main/java'
R = 'src/main/resources'
files = [os.path.join(root, f) for root, _, fs in os.walk(J)
         for f in fs if f.endswith('.java')]
ok = True

def check(label, cond, detail=''):
    global ok
    print(('OK  ' if cond else 'FAIL') + '  ' + label + (('  ' + detail) if detail else ''))
    if not cond: ok = False

# 1) 不应再有 NeoForge / Flywheel 编译期依赖
imp_neoforge, imp_flywheel = [], []
for f in files:
    s = open(f, encoding='utf-8').read()
    if re.search(r'^import net\.neoforged', s, re.M): imp_neoforge.append(f)
    if re.search(r'^import (dev\.engine_room|com\.simibubi)', s, re.M): imp_flywheel.append(f)
check('无 net.neoforged import', not imp_neoforge, str(imp_neoforge))
check('无 Flywheel/Create import', not imp_flywheel, str(imp_flywheel))

# 2) mixin 配置与源码一致
mixins_dir = J + '/com/arforcemobile/mixin'
src_mixins = {f[:-5] for f in os.listdir(mixins_dir) if f.endswith('.java')}
listed = set()
for cfg in ('arforcemobile.mixins.json', 'arforcemobile.immediatelyfast.mixins.json'):
    d = json.load(open(R + '/' + cfg))
    listed |= set(d.get('client', [])) | set(d.get('mixins', []))
    check(cfg + ' required=false', d.get('required') is False)
check('配置中的 mixin 都有源码', not (listed - src_mixins), str(sorted(listed - src_mixins)))
check('源码 mixin 都被配置引用', not (src_mixins - listed), str(sorted(src_mixins - listed)))

# 3) 配置字段引用
cfg = open(J + '/com/arforcemobile/ARForceConfig.java', encoding='utf-8').read()
fields = set(re.findall(r'public static final ARFConfigSpec\.ARFConfigValue<[^>]+>\s+(\w+)', cfg)) | {'SPEC'}
refs = set()
for f in files:
    refs |= set(re.findall(r'ARForceConfig\.([A-Z][A-Z0-9_]+)', open(f, encoding='utf-8').read()))
check('配置字段引用全部存在', not (refs - fields), str(sorted(refs - fields)))
check('配置键数量 == 25', len(fields - {'SPEC'}) == 25, str(len(fields - {'SPEC'})))

# 4) fabric.mod.json
fmj = json.load(open(R + '/fabric.mod.json'))
check('入口点为 ClientModInitializer', fmj['entrypoints']['client'] == ['com.arforcemobile.ARForceMobile'])
check('environment=client', fmj['environment'] == 'client')
check('minecraft=1.21.1', fmj['depends']['minecraft'] == '1.21.1')
check('两个 mixin 配置已声明', set(fmj['mixins']) == set(os.listdir(R)) - {'fabric.mod.json'})

# 5) 括号平衡（粗略）
unbalanced = []
for f in files:
    s = open(f, encoding='utf-8').read()
    s = re.sub(r'/\*.*?\*/', '', s, flags=re.S)
    s = re.sub(r'//[^\n]*', '', s)
    s = re.sub(r'"(?:\\.|[^"\\])*"', '""', s)
    s = re.sub(r"'(?:\\.|[^'\\])*'", '""', s)
    if s.count('{') != s.count('}'): unbalanced.append(f)
check('大括号平衡', not unbalanced, str(unbalanced))

# 6) 编译期 jar 齐备
libs = os.listdir('libs') if os.path.isdir('libs') else []
check('libs 含 AR/Sodium/ImmediatelyFast',
      any('acceleratedrendering' in x for x in libs)
      and any('sodium' in x for x in libs)
      and any('ImmediatelyFast' in x for x in libs), str(libs))

print('\n结果:', 'PASS' if ok else 'FAIL', '| java 文件', len(files), '| mixin', len(listed))
sys.exit(0 if ok else 1)
