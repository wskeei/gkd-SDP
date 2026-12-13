#!/usr/bin/env bash
set -euo pipefail

candidate="${1:-}"
[[ $# -eq 1 && "$candidate" =~ ^[0-9a-f]{40}$ ]] || exit 2
[[ "$(git rev-parse HEAD)" == "$candidate" ]] || exit 2
# Permit non-release commits to merge while signing, but not a newer release cut.
git merge-base --is-ancestor "$candidate" refs/remotes/origin/main
git diff --quiet "$candidate" refs/remotes/origin/main -- gradle/version.properties || {
    echo "Another version was cut on main while this release was in progress." >&2
    exit 1
}
for workflow in ci.yml codeql-java-kotlin.yml; do
    state="$(gh api --method GET "repos/$GITHUB_REPOSITORY/actions/workflows/$workflow/runs" \
        -f branch=main -f event=push -f head_sha="$candidate" -F per_page=1 \
        --jq '.workflow_runs[0] | [.status, .conclusion] | join(":")')"
    if [[ "$state" != "completed:success" ]]; then
        echo "$workflow has not passed for $candidate ($state)." >&2
        exit 1
    fi
done
