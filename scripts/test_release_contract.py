
import json
import tempfile
import unittest
from pathlib import Path
from release_contract import validate, verify_draft, prepare, upload_missing, verified_assets, certificate_digest

class ContractTest(unittest.TestCase):
    def test_certificate_digest_formats_and_ambiguity(self):
        digest = 'f0bc2247ed0427ea41948ead7c540b5515c500de92344e141d298fb1bb99bc4b'
        with tempfile.TemporaryDirectory() as tmp:
            report = Path(tmp) / 'signing.txt'
            for label in ('V2 Signer', 'V3 Signer', 'Signer #1'):
                report.write_text(f'Number of signers: 1\n{label}: certificate SHA-256 digest: {digest}\n')
                self.assertEqual(certificate_digest(report), digest)
            report.write_text(f'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: {digest}\nV3 Signer: certificate SHA-256 digest: {digest}\n')
            self.assertEqual(certificate_digest(report), digest)
            for text in ('Number of signers: 2\nV2 Signer: certificate SHA-256 digest: '+digest,
                         'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: '+digest+'\nV3 Signer: certificate SHA-256 digest: '+'0'*64):
                report.write_text(text+'\n')
                with self.assertRaises(ValueError): certificate_digest(report)

    def test_semver(self):
        self.assertFalse(validate('0.11.0', '267'))
        self.assertTrue(validate('1.0.0-rc.1', '270'))
        for v,c in [('01.0.0','267'), ('1.0.0-beta.01','267'), ('0.11.0+267','267'), ('0.11.0','0'), ('0.11.0','2147483648')]:
            with self.assertRaises(ValueError): validate(v,c)
    def test_prepare(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp); (p/'apk').write_bytes(b'test bytes')
            (p/'gradle').write_text('versionName = "0.11.0"\nversionCode = 267\n')
            (p/'badging').write_text("package: name='com.ams.megascu' versionCode='267' versionName='0.11.0'\n")
            prepare(p/'apk',p/'badging',p/'gradle',p/'dist','a'*40,p/'outputs')
            meta=json.loads((p/'dist/build.json').read_text()); self.assertEqual(meta['apk'],'MegasCU_0.11.0_267.apk')
            self.assertEqual(meta['commit'],'a'*40)
            self.assertTrue((p/'dist/MegasCU_0.11.0_267.apk.sha256').exists())
            with self.assertRaises(ValueError): prepare(p/'apk',p/'badging',p/'gradle',p/'dist','a'*40,p/'outputs')
            (p/'badging').write_text("package: name='com.ams.megascu' versionCode='268' versionName='0.11.0'\n")
            with self.assertRaises(ValueError): prepare(p/'apk',p/'badging',p/'gradle',p/'dist','a'*40,p/'outputs')
    def test_draft_guard(self):
        d=dict(tag_name='v0.11.0',name='MegasCU 0.11.0 — Build 267',draft=True,published_at=None,target_commitish='a'*40,prerelease=False,assets=[])
        old=dict(tag_name='v0.10.0_(266)',name='MegasCU 0.10.0 — Build 266',draft=False,assets=[dict(name='MegasCU_0.10.0-Build_266.apk')])
        args=('v0.11.0',d['name'],'a'*40,False,267)
        self.assertEqual(verify_draft([d,old],*args),d)
        for changed in [dict(d,draft=False),dict(d,published_at='2026-12-03'),dict(d,tag_name='v0.11.1'),dict(d,target_commitish='b'*40),dict(d,prerelease=True),dict(d,name='wrong')]:
            with self.assertRaises(ValueError): verify_draft([changed,old],*args)
        with self.assertRaises(ValueError): verify_draft([d,dict(old,name='MegasCU 0.10.0 — Build 268')],*args)
        with self.assertRaises(ValueError): verify_draft([d,d,old],*args)

    def test_partial_upload_recovery_and_no_clobber(self):
        expected={'app.apk': (10,'a'*64), 'app.apk.sha256': (20,'b'*64)}
        def asset(name):
            size,digest=expected[name]
            return dict(name=name, size=size, digest='sha256:'+digest, state='uploaded')
        draft=dict(id=42, draft=True, assets=[asset('app.apk')]); uploaded=[]
        def fetch():
            if not draft['draft']: raise ValueError('published')
            return draft
        def upload(name):
            uploaded.append(name); draft['assets'].append(asset(name))
        upload_missing(fetch,upload,42,expected)
        self.assertEqual(uploaded,['app.apk.sha256'])
        upload_missing(fetch,upload,42,expected)
        self.assertEqual(uploaded,['app.apk.sha256'])
        draft['assets'][0]['digest']='sha256:'+'c'*64
        with self.assertRaises(ValueError): upload_missing(fetch,upload,42,expected)
        draft['assets']=[dict(asset('app.apk'),state='starter')]
        with self.assertRaises(ValueError): upload_missing(fetch,upload,42,expected)
        draft['assets']=[asset('app.apk'),dict(name='other.apk')]
        with self.assertRaises(ValueError): upload_missing(fetch,upload,42,expected)
        draft['assets']=[]; draft['draft']=False
        with self.assertRaises(ValueError): upload_missing(fetch,upload,42,expected)
    def test_publication_during_upload_detected(self):
        expected={'app.apk':(10,'a'*64),'app.apk.sha256':(20,'b'*64)}
        draft=dict(id=42,draft=True,assets=[]); attempted=[]
        def fetch():
            if not draft['draft']: raise ValueError('published')
            return draft
        def upload(name):
            attempted.append(name); draft['draft']=False
        with self.assertRaises(ValueError): upload_missing(fetch,upload,42,expected)
        self.assertEqual(attempted,['app.apk'])

if __name__=='__main__': unittest.main()
