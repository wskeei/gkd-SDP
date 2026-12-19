"""Classify *both* sides of renames; unknown paths keep Android's existing checks."""
import json
import os
import re
import subprocess
from pathlib import Path


def scopes(paths):
    android = website = actions = False
    for path in paths:
        site = path.startswith(b'website/') or path == b'.github/workflows/website.yml'
        shared = path in {b'.github/ci/scope.py', b'.github/workflows/changes.yml',
                          b'.github/ci/test_scope.py'}
        website |= site or shared
        android |= not site
        actions |= path.startswith((b'.github/workflows/', b'.github/actions/'))
    return android, website, actions or android


def identify(event, event_name, head):
    if event_name not in {'push', 'pull_request'}:
        return True, True, True
    if event_name == 'pull_request':
        base = event['pull_request']['base']['sha']
        head = event['pull_request']['head']['sha']
        sep = '...'
    else:
        base = event['before']
        sep = '..'
    if not all(re.fullmatch('[a-f0-9]{40}', x) and x != '0' * 40 for x in (base, head)):
        return True, True, True
    paths = subprocess.check_output(
        ['git', 'diff', '--name-only', '--no-renames', '-z', base + sep + head, '--']
    ).split(b'\0')
    return scopes(p for p in paths if p)


if __name__ == '__main__':
    try:
        result = identify(json.loads(Path(os.environ['GITHUB_EVENT_PATH']).read_text()),
                          os.environ['GITHUB_EVENT_NAME'], os.environ['GITHUB_SHA'])
    except (ValueError, KeyError, OSError, subprocess.CalledProcessError) as e:
        print(f'Unable to classify changes; running all checks: {e}')
        result = True, True, True
    with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf8') as output:
        for key, value in zip(('android', 'website', 'actions'), result):
            print(f'{key}={str(value).lower()}', file=output)
