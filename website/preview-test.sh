#!/usr/bin/env bash
# Exercise production exports with an ordinary static server: no Next dev/server fallback.
set -euo pipefail
cd "$(dirname "$0")"
prefix="${NEXT_PUBLIC_BASE_PATH:-}"
[[ -z "$prefix" || "$prefix" =~ ^/[[:alnum:]_.-]+$ ]] || exit 2
port="${PORT:-4173}"
test -s out/index.html
test -s out/en/index.html
root="$(mktemp -d)"
trap '[[ -z "${pid:-}" ]] || kill "$pid" 2>/dev/null || true; rm -rf -- "$root"' EXIT
if [[ -n "$prefix" ]]; then
  ln -s "$PWD/out" "$root$prefix"
  export_dir="$root"
else
  export_dir="$PWD/out"
fi
python3 -m http.server "$port" --bind 127.0.0.1 --directory "$export_dir" >"$root/server.log" 2>&1 &
pid=$!
export SITE_URL="http://127.0.0.1:$port$prefix/"
for _ in {1..50}; do
  kill -0 "$pid" || { cat "$root/server.log"; exit 1; }
  curl -fsS -o /dev/null "$SITE_URL" 2>/dev/null && break
  sleep 0.1
done
curl -fsS -o /dev/null "$SITE_URL"
npm test
