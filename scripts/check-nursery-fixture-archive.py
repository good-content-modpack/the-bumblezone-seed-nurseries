"""Verify fixture exclusion, including resource paths shared by production."""
import os
import sys
from pathlib import Path
from zipfile import ZipFile


def payloads(roots):
    for root in roots:
        for source in root.rglob('*'):
            if source.is_file():
                yield source.relative_to(root).as_posix(), source.read_bytes()


def check(archive, fixture_roots, production_roots):
    expected = {}
    fixture_paths = {relative for relative, _ in payloads(fixture_roots)}
    for relative, data in payloads(production_roots):
        if relative in fixture_paths:
            if relative in expected and expected[relative] != data:
                raise ValueError('Ambiguous production overlap: ' + relative)
            expected[relative] = data
    with ZipFile(archive) as z:
        names = z.namelist()
        if len(names) != len(set(names)):
            raise ValueError('Duplicate shipping entry')
        for name in set(names) & fixture_paths:
            if name.endswith('.class') or name not in expected or z.read(name) != expected[name]:
                raise ValueError('Nursery fixture entry or different overlapping bytes: ' + name)
        if any('NurseryFinalizationGameTests' in name or name.endswith('/nursery-profile.txt') or name == 'nursery-profile.txt' for name in names):
            raise ValueError('Named native nursery fixture leaked')


if __name__ == '__main__':
    archive, fixture, production = sys.argv[1:]
    check(archive,[Path(p) for p in fixture.split(os.pathsep) if p],[Path(p) for p in production.split(os.pathsep) if p])
