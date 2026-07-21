#!/usr/bin/env bash
# Migration guard: Flyway migrations are append-only. Fails the build when a
# previously-merged migration under any db/migration directory is modified, deleted or
# renamed, and when two migrations share a version number.
set -euo pipefail

BASE_REF="${MIGRATION_GUARD_BASE:-origin/main}"
PATHSPEC='*db/migration/V*.sql'

git fetch origin main --quiet 2>/dev/null || true

if ! git rev-parse --verify --quiet "$BASE_REF" >/dev/null; then
  echo "migration-guard: base ref $BASE_REF not found; nothing to compare against." >&2
  exit 0
fi

if [ "$(git rev-parse "$BASE_REF")" = "$(git rev-parse HEAD)" ]; then
  echo "migration-guard: HEAD equals $BASE_REF; nothing to compare."
  exit 0
fi

violations="$(git diff --name-status --diff-filter=MDR "$BASE_REF"...HEAD -- "$PATHSPEC" || true)"
if [ -n "$violations" ]; then
  echo "migration-guard: FAIL - merged migrations are immutable. Offending files:" >&2
  echo "$violations" >&2
  echo "Fix forward with a NEW migration version instead of editing history." >&2
  exit 1
fi

added="$(git diff --name-only --diff-filter=A "$BASE_REF"...HEAD -- "$PATHSPEC" || true)"
existing="$(git ls-tree -r --name-only "$BASE_REF" | grep -E 'db/migration/V[0-9]+__.*\.sql$' || true)"

versions_of() {
  sed -E 's|.*/db/migration/V([0-9]+)__.*|\1|'
}

all_versions="$(printf '%s\n%s\n' "$existing" "$added" | sed '/^$/d' | versions_of | sort -n)"
duplicates="$(printf '%s\n' "$all_versions" | uniq -d)"
if [ -n "$duplicates" ]; then
  echo "migration-guard: FAIL - duplicate migration version number(s): $duplicates" >&2
  exit 1
fi

echo "migration-guard: OK"
