"""Offline check for local links in maintained guides, not plans or dated reviews."""

from pathlib import Path, PurePosixPath
import posixpath
import re
import unittest
from urllib.parse import unquote, urlsplit


ROOT = Path(__file__).resolve().parents[2]
# Inline links/images and reference definitions in this repository's Markdown.
LINK = re.compile(r"(?:\]\(\s*|^\s*\[[^]]+\]:\s*)(?:<([^>]+)>|([^\s)]+))")


def relative_links(markdown):
    fence = None
    for number, line in enumerate(markdown.splitlines(), 1):
        marker = re.match(r"^\s*(```+|~~~+)", line)
        if marker:
            if fence is None:
                fence = marker[1]
            elif marker[1].startswith(fence):
                fence = None
            continue
        if fence:
            continue
        for match in LINK.finditer(re.sub(r"`[^`]*`", "", line)):
            url = urlsplit(match[1] or match[2])
            if not url.scheme and not url.netloc and url.path and not url.path.startswith("/"):
                yield number, unquote(url.path)


def exact_path_exists(path):
    # Check actual names even on case-insensitive macOS/Windows filesystems.
    current = ROOT
    for part in PurePosixPath(posixpath.normpath(path)).parts:
        if part == ".." or not current.is_dir() or not any(p.name == part for p in current.iterdir()):
            return False
        current /= part
    return current.exists()


class DocumentationLinksTest(unittest.TestCase):
    def test_maintained_guides_resolve_local_paths(self):
        documents = [
            *ROOT.glob("*.md"),
            *ROOT.glob("docs/maintenance/*.md"),
            *ROOT.glob("docs/testing/*.md"),
            ROOT / "docs/releasing.md",
            ROOT / "docs/migrating-to-swipegap.md",
        ]
        broken = []
        for doc in sorted(documents):
            relative = doc.relative_to(ROOT).as_posix()
            for line, path in relative_links(doc.read_text(encoding="utf-8")):
                if not exact_path_exists(posixpath.join(posixpath.dirname(relative), path)):
                    broken.append(f"{relative}:{line}: {path}")
        if broken:
            self.fail("Broken local Markdown links:\n" + "\n".join(broken))

    def test_links_ignore_examples_and_external_targets(self):
        markdown = """[external](https://example.org) [anchor](#section) `[example](missing)`
```md
[example](missing)
```
[`guide`](../real%20file.md?raw=1#intro) ![logo](asset.png)
[reference]: <path with spaces.md>
"""
        self.assertEqual(list(relative_links(markdown)), [
            (5, "../real file.md"), (5, "asset.png"), (6, "path with spaces.md"),
        ])

    def test_local_targets_require_exact_case_and_stay_in_repo(self):
        self.assertTrue(exact_path_exists("docs/../README_DEV.md"))
        self.assertFalse(exact_path_exists("readme_dev.md"))
        self.assertFalse(exact_path_exists("../README_DEV.md"))
