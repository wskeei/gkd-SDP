#!/usr/bin/env bash
# Stdout is either empty (no release intended) or the canonical annotated tag name.
set -euo pipefail

candidate="${1:-}"
[[ $# -eq 1 && "$candidate" =~ ^[0-9a-f]{40}$ ]] || exit 2
[[ "$(git rev-parse HEAD)" == "$candidate" ]] || exit 2
[[ "$(git rev-parse refs/remotes/origin/main)" == "$candidate" ]] || exit 0

props=gradle/version.properties
current="$(git show "$candidate:$props")"
parent="$(git show "$candidate^1:$props")"
version_name() {
    sed -n 's/^versionName=//p' <<< "$1"
}
version="$(version_name "$current")"
previous="$(version_name "$parent")"
[[ "$version" != "$previous" ]] || exit 0
[[ "$version" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$ ]] || exit 2
tag="v$version"
if git show-ref --verify --quiet "refs/tags/$tag"; then
    if [[ "$(git cat-file -t "refs/tags/$tag")" != tag ||
          "$(git rev-parse "refs/tags/$tag^{commit}")" != "$candidate" ]]; then
        echo "$tag already exists but is not an annotated tag for this candidate." >&2
        exit 1
    fi
    # A duplicate event or a previously interrupted handoff must not move a tag.
    exit 0
fi
bash scripts/verify-release-metadata.sh --no-tag >&2
printf '%s\n' "$tag"
