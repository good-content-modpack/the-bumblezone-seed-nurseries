"""Pure provider metadata admission; only declared [[mods]], never dependency modIds."""
import sys
import tomllib


def require_provider(bytes_, mod_id):
    mods = tomllib.loads(bytes_.decode('utf-8')).get('mods', [])
    ids = [row.get('modId') for row in mods if isinstance(row, dict)] if isinstance(mods, list) else []
    if ids.count(mod_id) != 1:
        raise ValueError(f'Expected one provided mod {mod_id!r}, found {ids!r}')


if __name__ == '__main__':
    require_provider(sys.stdin.buffer.read(),sys.argv[1])
