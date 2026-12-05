#!/usr/bin/env python3
"""Owner-triggered release automation. Does not mutate main or replace published releases."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys

from release_contract import attach, gh, releases, require, validate, verified_assets, verify_draft
from build_counter import read_counter, reserve_counter, next_code, Counter


def build_code(release):
    codes = set(re.findall(r'\b(?:Build|Version\s*Code|VC)\s*[#:=-]?\s*([1-9][0-9]*)\b', release.get('name') or '', re.I))
    tag = release.get('tag_name') or ''
    match = re.search(r'_(?:\(([1-9][0-9]*)\)|([1-9][0-9]*))$', tag)
    if match:
        codes.add(match[1] or match[2])
    for asset in release.get('assets', []):
        match = re.fullmatch(r'MegasCU_.+?(?:-Build_([1-9][0-9]*)|_\(([1-9][0-9]*)\)|_([1-9][0-9]*))\.apk', asset.get('name', ''), re.I)
        if match:
            codes.add(next(x for x in match.groups() if x))
    require(len(codes) == 1, f'Build desconocido o contradictorio: {tag}')
    code = int(next(iter(codes)))
    require(0 < code <= 2147483647, f'Build fuera de rango: {tag}')
    return code


def canonical_tag(tag):
    return re.sub(r'_(?:\([1-9][0-9]*\)|[1-9][0-9]*)$', '', tag).removeprefix('v')


def semver_order(version):
    validate(version, '1')
    core, _, pre = version.partition('-')
    identifiers = tuple((0, int(i)) if i.isdigit() else (1, i) for i in pre.split('.')) if pre else ()
    return tuple(map(int, core.split('.'))), not pre, identifiers


def require_newer_version(items, version):
    candidate = semver_order(version)
    for release in items:
        if release.get('draft') is not True:
            tag = release.get('tag_name') or ''
            require(candidate > semver_order(canonical_tag(tag)), f'La versión debe superar la publicada {tag}')


def recovery_run():
    value = os.environ.get('RECOVERY_RUN', '').strip()
    require(not value or re.fullmatch(r'[1-9][0-9]*', value), 'ID de ejecución inválido')
    return value


def verify_recovery_origin(repo, run_id):
    run = json.loads(gh(f'repos/{repo}/actions/runs/{run_id}'))
    require(run.get('path', '').split('@', 1)[0] == '.github/workflows/build-release.yml' and
            run.get('event') == 'workflow_dispatch' and run.get('head_branch') == 'main' and
            run.get('status') == 'completed', 'El artefacto original debe provenir del workflow público de main')
    return run.get('head_sha')


def allocate(items, version, source_build, commit, recover=False):
    """Reserve globally unique build; retry only the same exact empty draft, never overwrite."""
    prerelease = validate(version, str(source_build))
    require(not prerelease or re.fullmatch(r'(?:beta|rc)\.[1-9][0-9]*', version.split('-', 1)[1]),
            'Usa -beta.N o -rc.N para versiones nuevas')
    require_newer_version(items, version)
    tag = 'v' + version
    matching = [r for r in items if canonical_tag(r.get('tag_name') or '') == version]
    require(len(matching) <= 1, 'Hay más de una release para esta versión')
    existing = matching[0] if matching else None
    if existing:
        require(existing.get('tag_name') == tag and existing.get('draft') is True and
                existing.get('published_at') is None and existing.get('target_commitish') == commit and
                existing.get('prerelease') is prerelease,
                'La versión ya existe o su borrador corresponde a otro commit; elige una versión nueva')
        code = build_code(existing)
        require(existing.get('name') == f'MegasCU {version} — Build {code}', 'Título del borrador incompatible')
        require(recover or not existing.get('assets'), 'El borrador ya contiene archivos. Revísalo o publica el borrador existente; no se reemplazarán.')
        require(code >= source_build and all(build_code(r) < code for r in items if r is not existing),
                'La reserva anterior ya no es el build más reciente')
        return code, existing
    require(not recover, 'Recuperación requiere el borrador de la reserva original')
    code = max([source_build] + [build_code(r) for r in items]) + 1
    validate(version, str(code))
    require(code <= 2100000000, "Límite de versionCode alcanzado")
    return code, None


def json_api(method, endpoint, data):
    result = subprocess.run(['gh', 'api', '--method', method, endpoint, '--input', '-'],
                            input=json.dumps(data), text=True, capture_output=True, check=True)
    return json.loads(result.stdout)


def current_commit():
    commit = os.environ.get('MEGASCU_SOURCE_COMMIT') or os.environ.get('SOURCE_COMMIT') or os.environ['GITHUB_SHA']
    require(re.fullmatch(r'[a-f0-9]{40}', commit) is not None and
            subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip() == commit,
            'El commit de compilación cambió')
    return commit


def reserve():
    require(os.environ.get('GITHUB_REF') == 'refs/heads/main', 'La publicación automática solo se prepara desde main')
    require(not os.environ.get('LEGACY_TAG') and not os.environ.get('LEGACY_COMMIT'), 'No combines los modos de publicación')
    repo = os.environ['GITHUB_REPOSITORY']; commit = current_commit()
    version = os.environ['VERSION_INPUT'].strip()
    source = Path('app/build.gradle.kts').read_text()
    codes = re.findall(r'^\s*versionCode\s*=\s*([0-9]+)\s*$', source, re.M)
    require(len(codes) == 1, 'Build base ambiguo')
    items = releases(repo)
    counter = read_counter(repo)
    recover = bool(recovery_run())
    code, existing = allocate(items, version, max(int(codes[0]), counter.code), commit, recover)
    require(not recover or code == counter.code, 'La reserva original ya no está vigente')
    reservation = Counter(code, 'public', version, commit)
    if code == counter.code:
        require(existing is not None and counter == reservation, 'Build reservado para otra compilación')
    else:
        reserve_counter(repo, counter, reservation)
    tag = 'v' + version
    title = f'MegasCU {version} — Build {code}'
    pre = validate(version, str(code))
    ref = subprocess.check_output(['git', 'ls-remote', 'origin', f'refs/tags/{tag}', f'refs/tags/{tag}^{{}}'], text=True)
    if ref.strip():
        refs = dict(line.split()[::-1] for line in ref.splitlines())
        require(existing is not None and refs.get(f'refs/tags/{tag}^{{}}', refs.get(f'refs/tags/{tag}')) == commit,
                'El tag ya existe o apunta a otro commit')
    if existing is None:
        notes = os.environ.get('RELEASE_NOTES', '').strip() or f'MegasCU {version}. Consulta el historial de cambios del proyecto.'
        existing = json_api('POST', f'repos/{repo}/releases', dict(tag_name=tag, target_commitish=commit,
                            name=title, body=notes, draft=True, prerelease=pre, make_latest='false'))
    fresh = verify_draft(releases(repo), tag, title, commit, pre, code)
    require(fresh['id'] == existing['id'] and (recover or not fresh.get('assets')), 'El borrador cambió durante la reserva')
    with open(os.environ['GITHUB_ENV'], 'a') as f:
        f.write(f'MEGASCU_RELEASE_VERSION={version}\nMEGASCU_RELEASE_CODE={code}\nREQUESTED_TAG={tag}\nEXPECTED_COMMIT={commit}\nAUTO_DRAFT_ID={fresh["id"]}\n')
    print(f'Borrador reservado: {title}')


def finish():
    repo = os.environ['GITHUB_REPOSITORY']; commit = current_commit()
    version = os.environ['MEGASCU_RELEASE_VERSION']; code = int(os.environ['MEGASCU_RELEASE_CODE'])
    tag = 'v' + version; title = f'MegasCU {version} — Build {code}'; pre = validate(version, str(code))
    require(os.environ['APK_VERSION'] == version and os.environ['APK_CODE'] == str(code), 'El APK no coincide con la reserva')
    items = releases(repo)
    require_newer_version(items, version)
    draft = verify_draft(items, tag, title, commit, pre, code)
    require(str(draft['id']) == os.environ['AUTO_DRAFT_ID'], 'El borrador reservado cambió')
    attach()
    names = [f'MegasCU_{version}_{code}.apk', f'MegasCU_{version}_{code}.apk.sha256', 'build.json']
    expected = {name: ((Path('dist')/name).stat().st_size, hashlib.sha256((Path('dist')/name).read_bytes()).hexdigest()) for name in names}
    draft = verify_draft(releases(repo), tag, title, commit, pre, code)
    require(str(draft['id']) == os.environ['AUTO_DRAFT_ID'] and verified_assets(draft, expected) == set(expected), 'No se verificaron todos los archivos')
    # The shared concurrency group serializes both workflows. Refuse stale/out-of-band publication.
    require(read_counter(repo) == Counter(code, 'public', version, commit), 'La reserva global cambió')
    if os.environ.get('PUBLISH_REQUEST', '').lower() == 'true':
        require_newer_version(releases(repo), version)
        result = json_api('PATCH', f'repos/{repo}/releases/{draft["id"]}', dict(draft=False, prerelease=pre, make_latest='false' if pre else 'true'))
        require(result.get('draft') is False and result.get('tag_name') == tag and result.get('prerelease') is pre,
                'No se pudo confirmar la publicación')
        # A draft becomes immutable to this workflow as soon as it is public.
        url = result.get('html_url', '')
        state = 'Publicada'
    else:
        url = draft.get('html_url', '')
        state = 'Borrador listo para revisión'
    with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as f:
        f.write(f'## {state}\n\n{title}\n\n[GitHub Release]({url})\n\nCommit: `{commit}`\n')


def source_defaults():
    src = Path('app/build.gradle.kts').read_text()
    codes = re.findall(r'^\s*versionCode\s*=\s*([0-9]+)\s*$', src, re.M)
    versions = re.findall(r'^\s*versionName\s*=\s*"([^"]+)"\s*$', src, re.M)
    require(len(codes) == len(versions) == 1, 'Versión base ambigua')
    return versions[0], int(codes[0])


def write_env(**values):
    with open(os.environ['GITHUB_ENV'], 'a') as f:
        for k, v in values.items():
            require('\n' not in str(v) and '\r' not in str(v), 'Valor de entorno inválido')
            f.write(f'{k}={v}\n')


def approved_source(repo, commit):
    # Only successful executions of this project's internal workflow, not arbitrary tags or runs.
    endpoint = f'repos/{repo}/actions/workflows/build-internal.yml/runs?head_sha={commit}&status=success&per_page=100'
    pages = json.loads(gh('--paginate', '--slurp', endpoint))
    return any(r.get('head_sha') == commit and r.get('conclusion') == 'success' and
               r.get('head_branch') == 'main' and r.get('event') == 'workflow_dispatch'
               for page in pages for r in page.get('workflow_runs', []))


def dispatch():
    require(os.environ.get('GITHUB_REF') == 'refs/heads/main', 'Ejecuta el workflow desde main')
    repo = os.environ['GITHUB_REPOSITORY']; commit = current_commit()
    internal = os.environ.get('INTERNAL_REQUEST', '').lower() == 'true'
    recover = recovery_run()
    original_head = None
    if recover:
        require(not internal, 'Internal no admite recuperación de releases')
        original_head = verify_recovery_origin(repo, recover)
    promoted = bool(os.environ.get('SOURCE_COMMIT'))
    require(not promoted or (not internal and ((recover and original_head == commit) or
            (bool(os.environ.get('VERSION_INPUT', '').strip()) and approved_source(repo, commit)))),
            'El SHA no corresponde a una prueba interna satisfactoria de main')
    os.environ['MEGASCU_SOURCE_COMMIT'] = commit
    write_env(MEGASCU_SOURCE_COMMIT=commit, MEGASCU_INTERNAL_BUILD=str(internal).lower())
    if not internal and os.environ.get('VERSION_INPUT', '').strip():
        reserve()
        return
    source_version, source_build = source_defaults()
    counter = read_counter(repo); items = releases(repo)
    release_floor = max([source_build] + [build_code(r) for r in items])
    if internal:
        require(not os.environ.get('LEGACY_TAG') and not os.environ.get('LEGACY_COMMIT'), 'Internal no admite releases')
        base = os.environ.get('VERSION_INPUT', '').strip() or source_version.split('-', 1)[0]
        require(re.fullmatch(r'(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)', base), 'Usa versión base X.Y.Z')
        code = next_code(counter.code, release_floor)
        version = f'{base}-dev.{code}'
        validate(version, str(code))
        reserve_counter(repo, counter, Counter(code, 'internal', version, commit))
        write_env(MEGASCU_RELEASE_VERSION=version, MEGASCU_RELEASE_CODE=code)
        print(f'Compilación interna {version} — Build {code}')
        return
    # Legacy drafts remain supported, but may never reuse an internal reservation.
    tag = os.environ.get('LEGACY_TAG', '')
    require(tag and os.environ.get('LEGACY_COMMIT') == commit, 'Introduce version pública o usa Build Internal APK')
    require(not source_version.split('-', 1)[-1].startswith('dev.'), 'DEV no se publica')
    pre = validate(source_version, str(source_build))
    require_newer_version(items, source_version)
    draft = verify_draft(items, tag, f'MegasCU {source_version} — Build {source_build}', commit, pre, source_build)
    require(tag == 'v' + source_version and (recover or not draft.get('assets')), 'Borrador legado no vacío o no canónico')
    reservation = Counter(source_build, 'legacy', source_version, commit)
    require(source_build >= release_floor, 'Borrador legado anterior a otro build reservado')
    require(not recover or counter == reservation, 'La reserva original ya no está vigente')
    if counter != reservation:
        require(source_build > counter.code, 'Borrador legado anterior al contador global; usa version pública nueva')
        reserve_counter(repo, counter, reservation)


if __name__ == '__main__':
    if sys.argv[1:] == ['dispatch']:
        dispatch()
    elif sys.argv[1:] == ['reserve']:
        raise SystemExit('Usa dispatch para reservar con el contador global')
    elif sys.argv[1:] == ['finish']:
        finish()
    else:
        raise SystemExit('Usa reserve o finish')
