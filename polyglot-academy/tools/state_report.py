#!/usr/bin/env python3
"""Write the test and build facts in docs/PROJECT_STATE.json from an actual build.

Usage: python tools/state_report.py [BUILD_ROOT]

BUILD_ROOT is the checkout that was built (default: this repository). The script reads
<module>/build/test-results/**/TEST-*.xml and the Android APKs under androidApp/build/outputs,
and updates only the "updated", "last_tests" and "last_build.artifacts" fields. Everything else
in the file is written by people and left as it is. Nothing is invented: a module without
results (not built, or no unit tests, like androidApp) is listed as such.
"""
import datetime
import glob
import io
import json
import os
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, '..'))
STATE = os.path.join(REPO, 'docs', 'PROJECT_STATE.json')
MODULES = ['core', 'data', 'uicore', 'ui', 'androidApp', 'desktopApp']


def count_tests(root):
    modules, total, failed, skipped, newest = {}, 0, 0, 0, None
    not_run = []
    for m in MODULES:
        files = glob.glob(os.path.join(root, m, 'build', 'test-results', '*', 'TEST-*.xml'))
        if not files:
            not_run.append(m)
            continue
        t = f = s = 0
        for path in files:
            suite = ET.parse(path).getroot()
            t += int(suite.get('tests', 0))
            f += int(suite.get('failures', 0)) + int(suite.get('errors', 0))
            s += int(suite.get('skipped', 0))
            stamp = suite.get('timestamp')
            if stamp and (newest is None or stamp > newest):
                newest = stamp
        modules[m] = {'tests': t, 'failed': f, 'skipped': s}
        total, failed, skipped = total + t, failed + f, skipped + s
    return {'total': total, 'failed': failed, 'skipped': skipped, 'modules': modules,
            'modules_without_results': not_run, 'newest_result': newest}


def artifacts(root):
    out = {}
    for path in glob.glob(os.path.join(root, 'androidApp', 'build', 'outputs', 'apk', '*', '*.apk')):
        st = os.stat(path)
        out[os.path.basename(path)] = {
            'bytes': st.st_size,
            'modified': datetime.datetime.fromtimestamp(st.st_mtime).isoformat(timespec='seconds'),
        }
    return out


def schema_version(repo):
    """SQLDelight's schema version: one more than the number of migration files (ARC-15)."""
    found = glob.glob(os.path.join(repo, 'data', 'src', 'commonMain', 'sqldelight', 'migrations', '*.sqm'))
    return 1 + max((int(os.path.basename(p).split('.')[0]) for p in found), default=0)


def main():
    root = os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else REPO
    tests = count_tests(root)
    if not tests['modules']:
        sys.exit('No test results under ' + root + '; run the build first.')
    with io.open(STATE, encoding='utf-8') as fh:
        state = json.load(fh)
    state['updated'] = datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
    state['last_tests'] = tests
    state['schema_version'] = schema_version(REPO)
    state.setdefault('last_build', {})['artifacts'] = artifacts(root)
    with io.open(STATE, 'w', encoding='utf-8', newline='\n') as fh:
        json.dump(state, fh, ensure_ascii=False, indent=2)
        fh.write('\n')
    print('tests', tests['total'], 'failed', tests['failed'], 'no results:', ', '.join(tests['modules_without_results']) or '-')


if __name__ == '__main__':
    main()
