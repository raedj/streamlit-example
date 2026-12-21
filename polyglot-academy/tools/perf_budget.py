#!/usr/bin/env python3
"""Check the Android APKs of a build against the size budget in docs/PERF_BUDGET.json (ADVISORY_BOARD REC-025).

Usage:
  python tools/perf_budget.py [BUILD_ROOT]                    check; exit 1 if a budget is exceeded
  python tools/perf_budget.py [BUILD_ROOT] --accept "reason"  record the measured values as the new baseline

BUILD_ROOT is the checkout that was built (default: this repository). For each APK under
androidApp/build/outputs/apk/<variant>/ the script measures the file size, the number of dex files,
the dex method references (from each dex header), and the bytes of native libraries and assets.
A value may grow by at most "max_growth" (a share, 0.10 = 10%) over its baseline; going over fails
the check until someone accepts the new size with a reason, which is kept in the file's history.
Pictures (image_asset_bytes) have a fixed limit instead, "max_bytes", which --accept does not raise (ART-17).
Nothing is estimated: a variant that was not built is reported as missing, not passed.

Start-up time and memory can only be measured on a phone: see docs/DEVICE_CHECKLIST_AR.md, item 1.6.
"""
import datetime
import glob
import io
import json
import os
import struct
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, '..'))
BUDGET = os.path.join(REPO, 'docs', 'PERF_BUDGET.json')
METRICS = ['apk_bytes', 'dex_files', 'dex_method_refs', 'native_lib_bytes', 'asset_bytes', 'image_asset_bytes']
IMAGE_TYPES = ('.png', '.webp', '.jpg', '.jpeg', '.gif', '.avif', '.svg')
# A dex header keeps the number of method references at byte 88 (method_ids_size, little-endian).
DEX_MAGIC = b'dex\n'
METHOD_IDS_OFFSET = 88


def measure(apk_path):
    """The budget metrics of one APK."""
    out = {'apk_bytes': os.path.getsize(apk_path), 'dex_files': 0, 'dex_method_refs': 0, 'native_lib_bytes': 0, 'asset_bytes': 0, 'image_asset_bytes': 0}
    with zipfile.ZipFile(apk_path) as z:
        for info in z.infolist():
            name = info.filename
            if name.lower().endswith(IMAGE_TYPES):
                out['image_asset_bytes'] += info.file_size
            if name.startswith('classes') and name.endswith('.dex') and '/' not in name:
                with z.open(info) as f:
                    head = f.read(METHOD_IDS_OFFSET + 4)
                if len(head) < METHOD_IDS_OFFSET + 4 or not head.startswith(DEX_MAGIC):
                    raise ValueError('not a dex file: ' + name)
                out['dex_files'] += 1
                out['dex_method_refs'] += struct.unpack_from('<I', head, METHOD_IDS_OFFSET)[0]
            elif name.startswith('lib/'):
                out['native_lib_bytes'] += info.file_size
            elif name.startswith('assets/'):
                out['asset_bytes'] += info.file_size
    return out


def find_apks(root):
    """Variant name ("debug", "release") -> APK path; the variant is the APK's folder name."""
    found = {}
    for path in sorted(glob.glob(os.path.join(root, 'androidApp', 'build', 'outputs', 'apk', '*', '*.apk'))):
        found[os.path.basename(os.path.dirname(path))] = path
    return found


def check(measured, budget):
    """Lines describing each metric and the list of failures (metric over its limit)."""
    growth = budget.get('max_growth', 0.10)
    lines, failures = [], []
    for variant in sorted(set(measured) | set(budget.get('baseline', {}))):
        base = budget.get('baseline', {}).get(variant)
        now = measured.get(variant)
        if now is None:
            lines.append(f'{variant}: not built, not checked')
            continue
        if base is None:
            lines.append(f'{variant}: no baseline yet; run with --accept to record one')
            failures.append(f'{variant}: no baseline')
            continue
        for m, cap in budget.get('max_bytes', {}).items():
            over = now[m] > cap
            lines.append(f'{variant} {m}: {now[m]} (fixed limit {cap}){"  OVER" if over else ""}')
            if over:
                failures.append(f'{variant} {m} {now[m]} > {cap}')
        for m in METRICS:
            if m in budget.get('max_bytes', {}):
                continue
            b, v = base.get(m), now[m]
            if b is None:
                lines.append(f'{variant} {m}: {v} (no baseline)')
                continue
            limit = int(b * (1 + growth))
            change = 0.0 if b == 0 else (v - b) / b
            over = v > limit
            lines.append(f'{variant} {m}: {v} (baseline {b}, {change:+.1%}, limit {limit}){"  OVER" if over else ""}')
            if over:
                failures.append(f'{variant} {m} {v} > {limit}')
    return lines, failures


def load_budget(path=BUDGET):
    if not os.path.exists(path):
        return {'max_growth': 0.10, 'baseline': {}, 'history': []}
    with io.open(path, encoding='utf-8') as f:
        return json.load(f)


def accept(measured, budget, reason, today):
    """The budget with [measured] as the new baseline, and a history line saying why."""
    if not reason.strip():
        raise ValueError('a reason is required')
    new = dict(budget)
    new['baseline'] = {**budget.get('baseline', {}), **measured}
    new['history'] = budget.get('history', []) + [{'date': today, 'reason': reason.strip(), 'values': measured}]
    return new


def main(argv):
    args = list(argv)
    reason = None
    if '--accept' in args:
        i = args.index('--accept')
        reason = args[i + 1] if i + 1 < len(args) else ''
        del args[i:i + 2]
    root = os.path.abspath(args[0]) if args else REPO
    apks = find_apks(root)
    if not apks:
        print('No APK found under ' + os.path.join(root, 'androidApp', 'build', 'outputs', 'apk'))
        return 2
    measured = {v: measure(p) for v, p in apks.items()}
    budget = load_budget()
    if reason is not None:
        new = accept(measured, budget, reason, datetime.date.today().isoformat())
        with io.open(BUDGET, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(new, f, ensure_ascii=False, indent=2)
            f.write('\n')
        print('Baseline recorded for: ' + ', '.join(sorted(measured)))
        return 0
    lines, failures = check(measured, budget)
    print('\n'.join(lines))
    if failures:
        print('\nBudget exceeded: ' + '; '.join(failures))
        print('If the growth is intended, run again with --accept "<reason>".')
        return 1
    print('\nWithin budget.')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
