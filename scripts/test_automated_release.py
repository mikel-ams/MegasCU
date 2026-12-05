import unittest
from automated_release import allocate, build_code, canonical_tag


class AutoReleaseTest(unittest.TestCase):
    commit = 'a' * 40

    def release(self, version, code, draft=False, tag=None, assets=None):
        return dict(tag_name=tag or 'v'+version, name=f'MegasCU {version} — Build {code}', draft=draft,
                    published_at=None if draft else '2026-12-04', target_commitish=self.commit,
                    prerelease='-' in version, assets=assets or [])

    def test_reserves_after_legacy_and_pending(self):
        items = [self.release('0.10.0', 266, tag='v0.10.0_(266)'), self.release('0.11.0', 267, True, 'v0.11.0_(267)')]
        self.assertEqual(allocate(items, '0.12.0-beta.1', 267, self.commit), (268, None))
        self.assertEqual(allocate(items, '0.12.0-rc.1', 270, self.commit), (271, None))
        self.assertEqual(allocate(items, '0.12.0', 267, self.commit), (268, None))
        with self.assertRaises(ValueError): allocate(items, '0.11.0', 267, self.commit)

    def test_reservation_retry(self):
        draft = self.release('0.12.0-beta.1', 268, True)
        self.assertEqual(allocate([draft], '0.12.0-beta.1', 267, self.commit), (268, draft))
        with self.assertRaises(ValueError): allocate([draft], '0.12.0-beta.1', 267, 'b'*40)
        with self.assertRaises(ValueError): allocate([dict(draft, assets=[dict(name='MegasCU_0.12.0-beta.1_268.apk')])], '0.12.0-beta.1', 267, self.commit)
        with self.assertRaises(ValueError): allocate([dict(draft, draft=False)], '0.12.0-beta.1', 267, self.commit)
        with self.assertRaises(ValueError): allocate([draft, self.release('0.12.0-beta.2', 269)], '0.12.0-beta.1', 267, self.commit)

    def test_high_build_does_not_allow_semver_downgrade(self):
        stable = self.release('0.10.0', 266, tag='v0.10.0_(266)')
        beta = self.release('0.12.0-beta.10', 268)
        with self.assertRaises(ValueError): allocate([stable], '0.9.0', 267, self.commit)
        with self.assertRaises(ValueError): allocate([stable, beta], '0.12.0-beta.2', 269, self.commit)
        self.assertEqual(allocate([stable, beta], '0.12.0-rc.1', 268, self.commit), (269, None))

    def test_partial_draft_only_reused_explicitly(self):
        draft = self.release('0.12.0', 268, True, assets=[dict(name='MegasCU_0.12.0_268.apk')])
        self.assertEqual(allocate([draft], '0.12.0', 268, self.commit, recover=True), (268, draft))
        with self.assertRaises(ValueError): allocate([], '0.12.0', 268, self.commit, recover=True)
        with self.assertRaises(ValueError): allocate([draft], '0.12.0', 269, self.commit, recover=True)

    def test_invalid_version_and_build(self):
        for version in ('0.12.0-beta.01', '0.12.0-alpha.1', '0.12.0+268', 'v0.12.0'):
            with self.assertRaises(ValueError): allocate([], version, 267, self.commit)
        with self.assertRaises(ValueError): allocate([], '0.12.0', 2147483647, self.commit)
        with self.assertRaises(ValueError): allocate([dict(tag_name='v0.10.0', name='unknown')], '0.12.0', 267, self.commit)
        with self.assertRaises(ValueError): build_code(self.release('0.10.0', 266, assets=[dict(name='MegasCU_0.10.0_265.apk')]))
        self.assertEqual(canonical_tag('v0.9.7-beta_(265)'), '0.9.7-beta')


if __name__ == '__main__': unittest.main()
