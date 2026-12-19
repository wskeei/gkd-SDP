"""Offline checks for SwipeGap's Chinese and English product surfaces (Python stdlib)."""
from collections import Counter
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
# java.util.Formatter: distinguish argument type/index, not word order or field width.
FORMAT = re.compile(r"%((?:\d+\$)?)([-#+ 0,(<]*)(?:\d+)?(?:\.\d+)?([tT][a-zA-Z]|[bBhHsScCdoxXeEfgGaA%n])")
ICU = re.compile(r"\{([A-Za-z_]\w*|\d+)(?=\s*[,}])")
HAN = re.compile(r"[\u3400-\u9fff]")
TOKEN = re.compile(r'//[^\n]*|/\*[\s\S]*?\*/|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|\w+|[^\s]')
SINK = {"Text", "toast", "showSnackbar", "setText", "setContentTitle", "setContentText", "setTicker"}
ARG = {"contentDescription", "title", "subtitle", "text", "placeholder", "supportingText",
       "stateDescription", "errorText", "confirmText", "dismissText", "actionLabel"}


def signature(value):
    implicit, previous, tokens = 0, 0, set()
    for m in FORMAT.finditer(value):
        pos, flags, typ = m.groups()
        if typ in ("n", "%"):
            continue
        if pos:
            ix = int(pos[:-1])
        elif "<" in flags:
            ix = previous
        else:
            implicit += 1
            ix = implicit
        tokens.add((ix, typ.lower()))
        previous = ix
    return sorted(tokens), sorted(set(ICU.findall(value)))


def catalog(directory):
    data, errors = {}, []
    for f in sorted(directory.glob("*.xml")):
        for el in ET.parse(f).getroot():
            if el.tag not in ("string", "plurals", "string-array") or el.get("translatable") == "false":
                continue
            k = el.tag, el.attrib["name"]
            if k in data:
                errors.append(f"{directory}: duplicate {k}")
            values = ({"other": el} if el.tag == "string" else
                      {item.get("quantity", str(i)): item for i, item in enumerate(el.findall("item"))})
            text = {name: "".join(elem.itertext()).strip() for name, elem in values.items()}
            if not text or not all(text.values()) or (el.tag == "plurals" and "other" not in text):
                errors.append(f"{f}: empty translation or missing plural other: {k}")
            data[k] = {name: signature(v) if el.get("formatted") != "false" else ([], []) for name, v in text.items()}
    return data, errors


def parity(res):
    base, errors = catalog(res / "values")
    locales = [d for d in (res / "values-zh", res / "values-en") if d.exists()]
    if base and not locales:
        errors.append(f"{res}: no Chinese/English resource pair")
    for d in locales:
        localized, es = catalog(d)
        errors.extend(es)
        for k in sorted(base.keys() ^ localized.keys()):
            errors.append(f"{d}: unmatched {k}")
        for k in sorted(base.keys() & localized.keys()):
            a, b = base[k], localized[k]
            if k[0] == "plurals":
                # CLDR plural categories differ by locale. Compare a locale-only category with 'other'.
                differs = any(a.get(q, a.get("other")) != b.get(q, b.get("other")) for q in a.keys() | b.keys())
            else:
                differs = a != b
            if differs:
                errors.append(f"{d}: inconsistent placeholders or array shape: {k}")
    return errors


def raw_sinks(source):
    """Direct UI literals only: matching logic, user data, logs and test fixtures are not UI."""
    previous = []
    for m in TOKEN.finditer(source):
        tok = m.group()
        if tok.startswith(("//", "/*")):
            continue
        if tok.startswith('"') and len(previous) >= 2:
            owner, op = previous[-2:]
            if (op == "(" and owner in SINK) or (op == "=" and owner in ARG):
                # Don't flag interpolation of data alone, icons, numbers or punctuation.
                v = re.sub(r"\$\{[^{}]*\}|\$\w+|\\[nrt]", "", tok)
                if HAN.search(v) or re.search("[A-Za-z]{2}", v):
                    yield source.count("\n", 0, m.start()) + 1, owner, tok
        previous = [*previous[-1:], tok]


def check(root):
    src = root / "app/src"
    errors = parity(src / "main/res")
    for flavor in src.iterdir():
        if not flavor.is_dir() or flavor.name in ("test", "androidTest", "testFixtures"):
            continue
        if flavor.name != "main" and (flavor / "res/values").exists():
            errors += parity(flavor / "res")
        for f in sorted(flavor.rglob("*.kt")):
            for line, owner, tok in raw_sinks(f.read_text(encoding="utf-8")):
                errors.append(f"{f.relative_to(root)}:{line}: localize {owner}: {tok[:65]}")
        for f in sorted((flavor / "res").glob("*/*.xml")):
            if f.parent.name.startswith("values"):
                continue
            for element in ET.parse(f).getroot().iter():
                for k, v in element.attrib.items():
                    if k in {"{http://schemas.android.com/apk/res/android}" + x for x in ("text", "hint", "contentDescription", "title", "summary")} and not v.startswith(("@", "?")) and (HAN.search(v) or re.search("[A-Za-z]{2}", v)):
                        errors.append(f"{f.relative_to(root)}: localize literal {v[:65]}")
    return errors


if __name__ == "__main__":
    issues = check(ROOT)
    for e in issues:
        print(e, file=sys.stderr)
    print(f"i18n: {len(issues)} finding(s)")
    sys.exit(bool(issues))
