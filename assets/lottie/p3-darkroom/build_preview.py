"""Reuse the already downloaded preview player; no runtime app dependency."""
import json
import re
from pathlib import Path

root=Path(__file__).resolve().parent
previous=(root.parent/'p3-light/preview.html').read_text(encoding='utf-8')
runtime=re.search(r'<script>(.*?)</script>',previous,re.S).group(1)
assets={p.stem:json.loads(p.read_text(encoding='utf-8')) for p in root.glob('p3_darkroom_*.json') if not any(old in p.stem for old in ['veritas','lux','mea'])}
template=(root/'preview-template.html').read_text(encoding='utf-8')
(root/'preview.html').write_text(template.replace('/*PLAYER*/',runtime).replace('/*ASSETS*/',json.dumps(assets)),encoding='utf-8')
print(f'Built self-contained preview with {len(assets)} assets.')
