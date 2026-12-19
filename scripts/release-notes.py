"""Extract a single tagged CHANGELOG entry for both release consumers."""
import argparse
import json
import re
from pathlib import Path


def extract(source, version, section_only=False):
    if not section_only:
        heading = rf"^## \[{re.escape(version)}\] - \d{{4}}-\d{{2}}-\d{{2}}$"
        sections = re.split(heading, source, flags=re.M)
        if len(sections) != 2:
            raise ValueError(f"expected one dated heading for {version}")
        source = re.split(r"^## ", sections[1], maxsplit=1, flags=re.M)[0]
    body = source.strip()
    if not body:
        raise ValueError("empty release notes")
    result = {"changelog": body}
    if tuple(map(int, version.split("."))) <= (3, 3, 0):
        return result  # Published historical format.
    pieces = re.split(r"^### (中文|English)[ \t]*$", body, flags=re.M)
    if len(pieces) != 5 or pieces[0].strip() or set(pieces[1::2]) != {"中文", "English"}:
        raise ValueError("expected one ### 中文 and one ### English section")
    notes = {("zh" if key == "中文" else "en"): text.strip()
             for key, text in zip(pieces[1::2], pieces[2::2])}
    if not all(any(line.strip() and not line.startswith("#") for line in note.splitlines())
               for note in notes.values()):
        raise ValueError("both translations require release note text")
    result["localizedChangelog"] = notes
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version")
    parser.add_argument("file", type=Path)
    parser.add_argument("--section-only", action="store_true")
    args = parser.parse_args()
    try:
        print(json.dumps(extract(args.file.read_text(encoding="utf-8"), args.version,
                                 args.section_only), ensure_ascii=False))
    except ValueError as exc:
        parser.exit(1, f"release notes error: {exc}\n")
