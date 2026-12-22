#!/usr/bin/env python3
"""Tests for perf_budget.py with small fake APKs. Run: python tools/test_perf_budget.py"""
import os, struct, sys, tempfile, unittest, zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import perf_budget as pb


def fake_dex(methods):
    head = bytearray(112)
    head[0:8] = b'dex\n035\x00'
    struct.pack_into('<I', head, pb.METHOD_IDS_OFFSET, methods)
    return bytes(head)


def fake_apk(path, methods=(100, 50), lib=1000, asset=200):
    with zipfile.ZipFile(path, 'w') as z:
        for i, m in enumerate(methods):
            z.writestr('classes.dex' if i == 0 else f'classes{i + 1}.dex', fake_dex(m))
        z.writestr('lib/arm64-v8a/libx.so', b'x' * lib)
        z.writestr('assets/a.bin', b'a' * asset)
        z.writestr('res/raw/classes9.dex', b'not counted: not at the top level')


class PerfBudgetTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = os.path.join(self.tmp.name, 'androidApp', 'build', 'outputs', 'apk', 'debug')
        os.makedirs(self.dir)
        self.apk = os.path.join(self.dir, 'androidApp-debug.apk')

    def tearDown(self):
        self.tmp.cleanup()

    def test_measures_dex_methods_libs_and_assets(self):
        fake_apk(self.apk)
        m = pb.measure(self.apk)
        self.assertEqual((2, 150, 1000, 200), (m['dex_files'], m['dex_method_refs'], m['native_lib_bytes'], m['asset_bytes']))
        self.assertEqual(os.path.getsize(self.apk), m['apk_bytes'])
        self.assertEqual({'debug': self.apk}, pb.find_apks(self.tmp.name))

    def test_growth_over_the_limit_fails_until_accepted(self):
        fake_apk(self.apk)
        base = {'debug': pb.measure(self.apk)}
        budget = pb.accept(base, {'max_growth': 0.10, 'baseline': {}, 'history': []}, 'first baseline', '2026-12-18')
        self.assertEqual([], pb.check(base, budget)[1])
        grown = {'debug': dict(base['debug'], dex_method_refs=166)}  # +10.7%
        self.assertEqual(['debug dex_method_refs 166 > 165'], pb.check(grown, budget)[1])
        within = {'debug': dict(base['debug'], dex_method_refs=165)}
        self.assertEqual([], pb.check(within, budget)[1])
        accepted = pb.accept(grown, budget, 'new speech engine', '2026-12-19')
        self.assertEqual([], pb.check(grown, accepted)[1])
        self.assertEqual(['first baseline', 'new speech engine'], [h['reason'] for h in accepted['history']])
        with self.assertRaises(ValueError):
            pb.accept(grown, budget, '  ', '2026-12-19')

    def test_pictures_have_a_fixed_limit_that_accepting_does_not_raise(self):
        fake_apk(self.apk)
        with zipfile.ZipFile(self.apk, 'a') as z:
            z.writestr('res/drawable/hero.webp', b'p' * 900)
            z.writestr('assets/photo.PNG', b'p' * 200)
        m = {'debug': pb.measure(self.apk)}
        self.assertEqual(1100, m['debug']['image_asset_bytes'])
        budget = pb.accept(m, {'max_bytes': {'image_asset_bytes': 1000}, 'baseline': {}, 'history': []}, 'pictures', '2026-12-21')
        self.assertEqual(['debug image_asset_bytes 1100 > 1000'], pb.check(m, budget)[1])
        budget['max_bytes']['image_asset_bytes'] = 1100
        self.assertEqual([], pb.check(m, budget)[1])

    def test_a_variant_without_baseline_fails_and_a_missing_build_is_reported(self):
        fake_apk(self.apk)
        m = {'debug': pb.measure(self.apk)}
        self.assertEqual(['debug: no baseline'], pb.check(m, {'baseline': {}})[1])
        lines, failures = pb.check({}, {'baseline': m})
        self.assertEqual([], failures)
        self.assertIn('debug: not built, not checked', lines)

    def test_frame_timing_is_judged_by_p90_and_overrun_and_startup_is_compared(self):
        def frames(name, p90, over):
            return {'className': 'x.FrameBenchmark', 'name': name, 'metrics': {'frameCount': {'median': 100}},
                    'sampledMetrics': {'frameDurationCpuMs': {'P90': p90}, 'frameOverrunMs': {'P95': over}}}
        def start(name, median):
            return {'className': 'x.StartupBenchmark', 'name': name, 'metrics': {'timeToInitialDisplayMs': {'median': median}}}
        data = {'benchmarks': [frames('home', 10.0, -2.0), frames('learn', 10.0, 3.0), frames('me', 13.0, -1.0),
                               start('coldStartWithoutProfile', 1000.0), start('coldStartWithBaselineProfile', 800.0)]}
        lines, failures = pb.timing(data, {})
        self.assertEqual(['FrameBenchmark.learn', 'FrameBenchmark.me'], failures)
        self.assertIn('baseline profile: cold start +20% faster (target 15%)', lines)

    def test_the_benchmark_build_is_not_size_checked(self):
        fake_apk(self.apk)
        other = os.path.join(self.tmp.name, 'androidApp', 'build', 'outputs', 'apk', 'benchmark')
        os.makedirs(other)
        fake_apk(os.path.join(other, 'androidApp-benchmark.apk'))
        self.assertEqual(['debug'], list(pb.find_apks(self.tmp.name)))

    def test_a_file_that_is_not_dex_is_an_error(self):
        with zipfile.ZipFile(self.apk, 'w') as z:
            z.writestr('classes.dex', b'PK not a dex')
        with self.assertRaises(ValueError):
            pb.measure(self.apk)


if __name__ == '__main__':
    unittest.main()
