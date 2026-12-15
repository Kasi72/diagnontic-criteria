import collections
import json
import re
import sys
from pathlib import Path

import pymupdf

document = pymupdf.open(sys.argv[1])
entry_code = re.compile(r'[0-9A-Z][A-Z][0-9A-Z]{2}(?:\.[0-9A-Z]{1,2})?')
group_heading = re.compile(r'(.+?)\s+\(BlockL[123][‑–-][A-Z0-9]+\)$')
chapters = {'06': 'Mental, behavioural or neurodevelopmental disorders',
            '07': 'Sleep-wake disorders',
            '17': 'Conditions related to sexual health'}
entries = []
current = None
chapter = None
group = None
seen = set()
for physical, page in enumerate(document, 1):
    lines = []
    printed = None
    for block_id, block in enumerate(page.get_text('dict')['blocks']):
        for line in block.get('lines', ()):
            text = ''.join(s['text'] for s in line['spans']).strip()
            if not text:
                continue
            x, y = line['bbox'][:2]
            if y > 765 and text.isdecimal():
                printed = int(text)
            if 35 <= y < 765 and not text.startswith('INTERNATIONAL CLASSIFICATION OF DISEASES'):
                lines.append((x,y,block_id,text,line['spans'][0]['font']))
    for i,(x,y,b,text,font) in enumerate(lines):
        match = re.fullmatch(r'CHAPTER (\d+)', text)
        if match:
            chapter = chapters.get(match[1])
            group = chapter
            current = None
            continue
        if re.match(r'^(SUPPLEMENTARY SECTION|Section V)', text, re.I):
            chapter = None
            current = None
        if chapter is None:
            continue
        block = group_heading.fullmatch(text)
        if block and 'Narrow' in font and x < 85:
            group = block[1]
            current = None
            continue
        if entry_code.fullmatch(text) and x < 85 and i+1 < len(lines):
            title_lines = []
            j = i + 1
            while j < len(lines):
                px, py, pb, part, style = lines[j]
                if px < 100 or 'Bold' not in style or (not title_lines and abs(py-y)>3) or (title_lines and pb != lines[i+1][2]):
                    break
                title_lines.append(part)
                j += 1
            if title_lines and text not in seen:
                seen.add(text)
                current = {'code':text, 'title':' '.join(title_lines), 'chapter':chapter,'group':group,
                           'pdfPage':physical,'printedPage':printed,'paragraphs':[]}
                entries.append(current)
                current['_skip'] = j
                current['_last'] = None
                continue
        if current is None or i < current['_skip'] and current['pdfPage'] == physical:
            continue
        if x < 85 and 'Narrow' in font and 'Block' in text:
            current = None
            continue
        key = (physical, b)
        if current['_last'] == key and current['paragraphs']:
            current['paragraphs'][-1] += ' ' + text
        else:
            current['paragraphs'].append(text)
        current['_last'] = key
for entry in entries:
    del entry['_skip'], entry['_last']
counts = collections.Counter(e['chapter'] for e in entries)
print(len(entries),counts)
for code in ('6A00','6A00.0','6A20','6A70','6B00','6B40','7A00','HA00'):
    e=next(x for x in entries if x['code']==code)
    print(code,e['title'],e['group'],e['pdfPage'],e['printedPage'],len(e['paragraphs']))
assert len(entries)>500
assert sum(len(e['code'])==4 for e in entries if e['chapter']==chapters['06'])==161
Path(sys.argv[2]).write_text(json.dumps(entries,ensure_ascii=False,separators=(',',':')),encoding='utf-8')

