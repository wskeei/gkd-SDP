#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
GENERATE_SCRIPT="${SCRIPT_DIR}/generate-update-manifest.sh"
TEST_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/swipegap-update-manifest.XXXXXX")"
mkdir -p "$TEST_ROOT/gradle"
git -C "$TEST_ROOT" init -q
git -C "$TEST_ROOT" config user.email test@example.invalid
git -C "$TEST_ROOT" config user.name "Update Manifest Test"

cat > "$TEST_ROOT/gradle/version.properties" <<'EOF'
versionName=2.1.0
versionCode=99
upstreamBase=1.12.1
upstreamVersionCode=92
EOF
cat > "$TEST_ROOT/CHANGELOG.md" <<'EOF'
# Changelog

## [Unreleased]

- Work in progress.

## [2.1.0] - 2026-08-09

### Added

- A quoted "reason" and a newline-aware manifest.

## [Older]

- Do not include this section.
EOF
git -C "$TEST_ROOT" add .
git -C "$TEST_ROOT" commit -q -m fixture
git -C "$TEST_ROOT" tag v2.1.0
printf 'apk bytes with a checksum\n' > "$TEST_ROOT/app-release.apk"

RELEASE_ROOT="$TEST_ROOT" "$GENERATE_SCRIPT" \
    --apk "$TEST_ROOT/app-release.apk" \
    --tag v2.1.0 \
    --output "$TEST_ROOT/swipegap-update.json"

python3 - "$TEST_ROOT/swipegap-update.json" "$TEST_ROOT/app-release.apk" <<'PY'
import hashlib
import json
import pathlib
import sys

manifest = json.loads(pathlib.Path(sys.argv[1]).read_text())
apk = pathlib.Path(sys.argv[2]).read_bytes()
assert manifest["versionCode"] == 99
assert manifest["versionName"] == "2.1.0"
assert manifest["downloadUrl"] == "https://github.com/wskeei/SwipeGap/releases/download/v2.1.0/app-release.apk"
assert manifest["fileSize"] == len(apk)
assert manifest["sha256"] == hashlib.sha256(apk).hexdigest()
assert 'quoted "reason"' in manifest["changelog"]
assert "Do not include this section" not in manifest["changelog"]
assert manifest["versionLogs"] == []
PY

if RELEASE_ROOT="$TEST_ROOT" "$GENERATE_SCRIPT" \
    --apk "$TEST_ROOT/app-release.apk" \
    --tag v2.1.1 \
    --output "$TEST_ROOT/mismatched.json" >/dev/null 2>&1; then
    printf 'FAIL: mismatched stable tag should fail\n' >&2
    exit 1
fi

cat > "$TEST_ROOT/gradle/version.properties" <<'EOF'
versionName=2.1.0-beta.1
versionCode=100
upstreamBase=1.12.1
upstreamVersionCode=92
EOF
cat > "$TEST_ROOT/CHANGELOG.md" <<'EOF'
# Changelog

## [Unreleased]

- Work in progress.

## [2.1.0-beta.1] - 2026-08-09

### Added

- A prerelease that must be rejected by the stable release policy.
EOF
git -C "$TEST_ROOT" add gradle/version.properties CHANGELOG.md
git -C "$TEST_ROOT" commit -q -m prerelease-fixture
git -C "$TEST_ROOT" tag v2.1.0-beta.1

if RELEASE_ROOT="$TEST_ROOT" "$GENERATE_SCRIPT" \
    --apk "$TEST_ROOT/app-release.apk" \
    --tag v2.1.0-beta.1 \
    --output "$TEST_ROOT/prerelease.json" >/dev/null 2>&1; then
    printf 'FAIL: prerelease tag should fail\n' >&2
    exit 1
fi

# Simulate a future release (no new repository release or tag is published).
cat > "$TEST_ROOT/gradle/version.properties" <<'EOF'
versionName=3.4.0
versionCode=110
upstreamBase=1.12.1
upstreamVersionCode=92
EOF
cat > "$TEST_ROOT/CHANGELOG.md" <<'EOF'
## [Unreleased]

- Unrelated.

## [3.4.0] - 2026-12-19

### 中文

- 新增“测试”。

### English

- Add "test".

## [3.3.0] - 2026-12-19

- Historical.
EOF
RELEASE_ROOT="$TEST_ROOT" "$GENERATE_SCRIPT" --apk "$TEST_ROOT/app-release.apk" --tag v3.4.0 --output "$TEST_ROOT/localized.json"
python3 - "$TEST_ROOT/localized.json" <<'PYTEST'
import json, sys
with open(sys.argv[1], encoding="utf-8") as f:
    data = json.load(f)
assert data["localizedChangelog"] == {"zh": "- 新增“测试”。", "en": '- Add "test".'}
assert data["changelog"] == '### 中文\n\n- 新增“测试”。\n\n### English\n\n- Add "test".'
PYTEST
for malformed in '### 中文' '### English' $'### 中文\n\n### English\n- Only English.' $'### 中文\n- 中\n### 中文\n- 重复\n### English\n- Test'; do
    printf '## [3.4.0] - 2026-12-19\n\n%s\n' "$malformed" > "$TEST_ROOT/CHANGELOG.md"
    if RELEASE_ROOT="$TEST_ROOT" "$SCRIPT_DIR/verify-release-metadata.sh" --no-tag >/dev/null 2>&1; then
        echo "FAIL: invalid bilingual notes accepted" >&2
        exit 1
    fi
done

printf 'PASS: update manifest generator tests\n'
