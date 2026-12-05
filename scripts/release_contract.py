#!/usr/bin/env python3
"""Manual distribution contract. Never creates a tag, publishes or replaces an asset."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from urllib.parse import quote

SEMVER = re.compile(r'(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?')


def certificate_digest(report):
    """Read the single signing certificate from apksigner --verbose --print-certs."""
    report = Path(report).read_text()
    require(re.findall(r'^Number of signers: (\d+)$', report, re.M) == ['1'], 'APK must have one signer')
    digests = set(re.findall(
        r'^(?:V[0-9.]+ Signer|Signer #[0-9]+):? certificate SHA-256 digest: ([a-fA-F0-9]{64})$',
        report, re.M))
    require(len(digests) == 1, 'APK certificate digest missing or ambiguous')
    return digests.pop().lower()


def require(ok, message):
    if not ok:
        raise ValueError(message)


def validate(version, code):
    match = SEMVER.fullmatch(version)
    require(match is not None, 'versionName must be clean SemVer (no build metadata)')
    require(all(int(n) <= 2147483647 for n in match.groups()[:3]), 'SemVer core out of range')
    require(not any(x.isdigit() and len(x) > 1 and x.startswith('0') for x in (match[4] or '').split('.')), 'invalid prerelease')
    require(re.fullmatch(r'[1-9][0-9]*', str(code)) is not None and int(code) <= 2147483647, 'invalid versionCode')
    return bool(match[4])


def prepare(apk, badging, gradle, out, commit, outputs):
    badging = Path(badging).read_text()
    match = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'", badging, re.M)
    require(match is not None, 'APK metadata missing')
    package, code, version = match.groups()
    require(package == 'com.ams.megascu' and 'application-debuggable' not in badging, 'invalid package or debug APK')
    prerelease = validate(version, code)
    src = Path(gradle).read_text()
    override_version = os.environ.get('MEGASCU_RELEASE_VERSION')
    override_code = os.environ.get('MEGASCU_RELEASE_CODE')
    require((override_version is None) == (override_code is None), 'incomplete release override')
    if override_version is not None:
        require(override_version == version and override_code == code, 'workflow/APK version mismatch')
    else:
        require(re.findall(r'^\s*versionName\s*=\s*"([^"]+)"\s*$', src, re.M) == [version], 'Gradle/APK version mismatch')
        require(re.findall(r'^\s*versionCode\s*=\s*([0-9]+)\s*$', src, re.M) == [code], 'Gradle/APK build mismatch')
    require(re.fullmatch(r'[a-f0-9]{40}', commit) is not None, 'invalid commit')
    out = Path(out); out.mkdir(exist_ok=True)
    name = f'MegasCU_{version}_{code}.apk'
    dest = out / name
    require(not dest.exists(), 'output already exists')
    shutil.copyfile(apk, dest)
    digest = hashlib.sha256(dest.read_bytes()).hexdigest()
    (out / (name + '.sha256')).write_text(f'{digest}  {name}\n')
    internal = os.environ.get('MEGASCU_INTERNAL_BUILD') == 'true'
    require(internal == bool(re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+-dev\.[0-9]+', version)), 'internal identity mismatch')
    (out / 'build.json').write_text(json.dumps(dict(versionName=version, versionCode=int(code), tag=None if internal else 'v'+version,
        commit=commit, package=package, apk=name, channel='Internal' if internal else ('Preliminary' if prerelease else 'Stable'),
        internal=internal, sha256=digest), indent=2)+'\n')
    with open(outputs, 'a') as f:
        f.write(f'version={version}\ncode={code}\nartifact={dest.stem}\n')


def gh(*args):
    return subprocess.check_output(['gh', 'api', *args], text=True)


def releases(repo):
    # --slurp produces one array containing every page. Drafts require write access.
    return [r for page in json.loads(gh('--paginate', '--slurp', f'repos/{repo}/releases?per_page=100')) for r in page]


def verify_draft(items, tag, title, commit, prerelease, code):
    matches = [r for r in items if r.get('tag_name') == tag]
    require(len(matches) == 1, 'expected one authorized draft')
    r = matches[0]
    require(r.get('draft') is True and r.get('published_at') is None, 'public release is immutable')
    require(r.get('name') == title and r.get('prerelease') is prerelease, 'draft title/channel mismatch')
    require(r.get('target_commitish') == commit, 'draft must target the approved exact commit SHA')
    for other in items:
        if other.get('draft') is True:
            continue
        # Historical titles/tags or canonical title; refuse unknown published builds.
        codes = set(re.findall(r'\b(?:Build|Version\s*Code|VC)\s*[#:=-]?\s*([1-9][0-9]*)\b', other.get('name') or '', re.I))
        m = re.search(r'_(?:\(([1-9][0-9]*)\)|([1-9][0-9]*))$', other.get('tag_name') or '')
        if m: codes.add(m[1] or m[2])
        for a in other.get('assets', []):
            m = re.fullmatch(r'MegasCU_.+?(?:-Build_([1-9][0-9]*)|_\(([1-9][0-9]*)\)|_([1-9][0-9]*))\.apk', a.get('name', ''), re.I)
            if m: codes.add(next(x for x in m.groups() if x))
        require(len(codes) == 1 and int(next(iter(codes))) < int(code), 'published build unknown, contradictory or not lower')
    return r


def verified_assets(draft, expected):
    """Recognize only byte-identical uploaded assets. Never replace/delete a public or draft asset."""
    seen = set()
    for asset in draft.get('assets', []):
        name = asset.get('name', '')
        if name not in expected:
            require(not name.lower().endswith(('.apk', '.sha256', '.sha256sum')), 'unexpected APK/checksum in draft')
            continue
        require(name not in seen, 'duplicate draft asset')
        size, digest = expected[name]
        require(asset.get('state') == 'uploaded' and asset.get('size') == size and
                asset.get('digest') == 'sha256:' + digest, 'draft asset differs or cannot be verified; review manually')
        seen.add(name)
    return seen


def upload_missing(fetch, upload, release_id, expected):
    """Idempotent retry after partial upload; fetch validates draft/commit immediately before and after POST."""
    for name in expected:
        draft = fetch()
        require(draft['id'] == release_id, 'draft changed')
        if name in verified_assets(draft, expected):
            continue
        upload(name)
        fresh = fetch()
        require(fresh['id'] == release_id and name in verified_assets(fresh, expected), 'upload not verified')
    final = fetch()
    require(final['id'] == release_id and verified_assets(final, expected) == set(expected), 'draft upload incomplete')


def attach():
    repo = os.environ['GITHUB_REPOSITORY']; commit = os.environ.get('MEGASCU_SOURCE_COMMIT') or os.environ['GITHUB_SHA']
    tag = os.environ['REQUESTED_TAG']; version = os.environ['APK_VERSION']; code = os.environ['APK_CODE']
    prerelease = validate(version, code)
    require(os.environ.get('MEGASCU_INTERNAL_BUILD') != 'true' and not re.search(r'-dev(?:\.|$)', version, re.I), 'DEV cannot be published')
    require(tag == 'v'+version and os.environ['EXPECTED_COMMIT'] == commit and re.fullmatch(r'[a-f0-9]{40}', commit), 'tag/commit not approved')
    require(subprocess.check_output(['git','rev-parse','HEAD'], text=True).strip() == commit, 'checkout differs')
    # A draft does not need a Git tag. Existing refs must resolve to exactly this commit.
    ref = subprocess.run(['git','ls-remote','origin',f'refs/tags/{tag}',f'refs/tags/{tag}^{{}}'], check=True, text=True, capture_output=True).stdout
    if ref.strip():
        refs = dict(line.split()[::-1] for line in ref.splitlines())
        require(refs.get(f'refs/tags/{tag}^{{}}', refs.get(f'refs/tags/{tag}')) == commit, 'tag points elsewhere')
    title = f'MegasCU {version} — Build {code}'
    draft = verify_draft(releases(repo), tag, title, commit, prerelease, code)
    release_id = draft['id']; apk = f'MegasCU_{version}_{code}.apk'
    filenames = [apk, apk+'.sha256']
    if os.environ.get('MEGASCU_RELEASE_VERSION') is not None:
        filenames.append('build.json')
    meta = json.loads(Path('dist/build.json').read_text())
    require(meta.get('commit') == commit and meta.get('apk') == apk and meta.get('versionName') == version and
            meta.get('versionCode') == int(code) and meta.get('tag') == tag and meta.get('package') == 'com.ams.megascu', 'artifact identity mismatch')
    expected = {name: ((Path('dist')/name).stat().st_size,
                      hashlib.sha256((Path('dist')/name).read_bytes()).hexdigest()) for name in filenames}
    require(meta.get('sha256') == expected[apk][1] and (Path('dist')/(apk+'.sha256')).read_text() ==
            f'{expected[apk][1]}  {apk}\n', 'artifact hash mismatch')
    def fetch():
        return verify_draft(releases(repo), tag, title, commit, prerelease, code)
    def upload(name):
        gh('-X', 'POST', f'https://uploads.github.com/repos/{repo}/releases/{release_id}/assets?name={quote(name, safe="")}',
           '-H', 'Content-Type: application/octet-stream', '--input', str(Path('dist')/name))
    upload_missing(fetch, upload, release_id, expected)


if __name__ == '__main__':
    if sys.argv[1] == 'prepare': prepare(*sys.argv[2:])
    elif sys.argv[1] == 'attach': attach()
    elif sys.argv[1] == 'cert-digest': print(certificate_digest(sys.argv[2]))
    else: raise SystemExit('unknown command')
