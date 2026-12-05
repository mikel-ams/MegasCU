"""Durable build allocator shared by both signed workflows. Never writes main or tags."""
from dataclasses import dataclass
import json
import re
import subprocess

from release_contract import require

BRANCH = 'megascu-build-counter'
MAX_CODE = 2100000000


@dataclass(frozen=True)
class Counter:
    code: int = 0
    mode: str = ''
    version: str = ''
    source: str = ''
    head: str = ''
    tree: str = ''

    def __eq__(self, other):
        if not isinstance(other, Counter):
            return NotImplemented
        return (self.code, self.mode, self.version, self.source) == (other.code, other.mode, other.version, other.source)


def api(method, endpoint, data=None, missing=False):
    command = ['gh', 'api', '--method', method, endpoint]
    if data is not None:
        command += ['--input', '-']
    r = subprocess.run(command, input=json.dumps(data) if data is not None else None,
                       text=True, capture_output=True)
    if missing and r.returncode and 'HTTP 404' in r.stderr:
        return None
    if r.returncode:
        raise RuntimeError(f'GitHub counter API failed: {r.stderr.strip()}')
    return json.loads(r.stdout)


def parse_counter(message, head='', tree=''):
    match = re.fullmatch(r'MegasCU build reservation: ([1-9][0-9]*) (internal|public|legacy) ([0-9A-Za-z.-]+) ([a-f0-9]{40})', message.strip())
    require(match is not None, 'Contador global ilegible; no se reinicia automáticamente')
    code, mode, version, source = match.groups()
    require(int(code) <= MAX_CODE, 'Contador fuera de rango')
    return Counter(int(code), mode, version, source, head, tree)


def read_counter(repo):
    prefix = f'repos/{repo}/git'
    ref = api('GET', f'{prefix}/ref/heads/{BRANCH}', missing=True)
    if ref is None:
        return Counter()
    head = ref['object']['sha']
    require(ref['object']['type'] == 'commit', 'Referencia del contador inválida')
    commit = api('GET', f'{prefix}/commits/{head}')
    return parse_counter(commit['message'], head, commit['tree']['sha'])


def next_code(*floors):
    require(bool(floors) and all(type(n) is int and 0 <= n <= MAX_CODE for n in floors), 'Build base inválido')
    code = max(floors) + 1
    require(code <= MAX_CODE, 'Límite global de build alcanzado')
    return code


def reserve_counter(repo, previous, reservation):
    require(previous.code < reservation.code <= MAX_CODE, 'Build no creciente')
    current = read_counter(repo)
    require(current.head == previous.head and current == previous, 'El contador cambió; vuelve a ejecutar')
    prefix = f'repos/{repo}/git'
    parent = previous.head or reservation.source
    tree = previous.tree or api('GET', f'{prefix}/commits/{reservation.source}')['tree']['sha']
    message = f'MegasCU build reservation: {reservation.code} {reservation.mode} {reservation.version} {reservation.source}'
    parse_counter(message)
    commit = api('POST', f'{prefix}/commits', dict(message=message, tree=tree, parents=[parent]))
    head = commit['sha']
    if previous.head:
        # Non-force update: concurrent sibling reservations cannot both advance the reference.
        api('PATCH', f'{prefix}/refs/heads/{BRANCH}', dict(sha=head, force=False))
    else:
        api('POST', f'{prefix}/refs', dict(ref=f'refs/heads/{BRANCH}', sha=head))
    fresh = read_counter(repo)
    require(fresh.head == head and fresh == reservation, 'No se confirmó la reserva global')
    return fresh
