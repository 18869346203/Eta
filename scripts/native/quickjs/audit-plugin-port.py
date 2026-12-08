#!/usr/bin/env python3
"""Read-only port audit. No Gradle, native loading, plugin execution or network."""
from pathlib import Path
import hashlib
import json
import re
import subprocess

ROOT = Path(__file__).resolve().parents[3]
SOURCE = '3b378f33'
MAIN = 'app/src/main/kotlin/io/github/mangi/eta/agent/plugin'
TEST = 'app/src/test/kotlin/io/github/mangi/eta/agent/plugin'

def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT)

paths = git('ls-tree', '-r', '--name-only', SOURCE, MAIN, TEST).decode().splitlines()
assert len(paths) == 22, f'Unexpected source inventory: {len(paths)}'
rows = []
for path in paths:
    data = (ROOT / path).read_bytes()
    original = git('show', f'{SOURCE}:{path}')
    rows.append({'path': path, 'source_identical': data == original,
                 'sha256': hashlib.sha256(data).hexdigest()})
    assert b'io.github.mangi.eta.agent.model.provider.' not in data
    assert b'io.github.mangi.eta.agent.model.catalog.' not in data
    assert b'io.github.mangi.eta.ui.' not in data

for path in ['scripts/native/quickjs/eta_quickjs_jni.c',
             'app/src/main/jniLibs/arm64-v8a/libeta_quickjs.so',
             'app/src/main/assets/licenses/quickjs-ng-MIT.txt']:
    data = (ROOT / path).read_bytes()
    assert data == git('show', f'{SOURCE}:{path}'), f'Upstream artifact changed: {path}'
    rows.append({'path': path, 'source_identical': True,
                 'sha256': hashlib.sha256(data).hexdigest()})

bridge = (ROOT / MAIN / 'js/QuickJsNativeBridge.kt').read_text()
so = ROOT / 'app/src/main/jniLibs/arm64-v8a/libeta_quickjs.so'
symbols = subprocess.check_output(['readelf', '-Ws', str(so)], text=True)
methods = re.findall(r'external fun (\w+)', bridge)
for method in methods:
    assert 'Java_io_github_mangi_eta_agent_plugin_js_QuickJsNativeBridge_' + method in symbols
assert len(methods) == 5
print(json.dumps({'source': git('rev-parse', SOURCE).decode().strip(),
                  'upstream_plugin_files': len(paths), 'jni_exports_checked': methods,
                  'files': rows,
                  'limits': ['static audit only; no compilation or tests executed',
                             'upstream ELF has 4 KiB LOAD alignment; rebuild for 16 KiB']},
                 ensure_ascii=False, indent=2))
