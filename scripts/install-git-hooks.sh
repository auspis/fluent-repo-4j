#!/bin/sh

# Installs the versioned Git hooks of this repository. Every Maven build runs it, so it is quiet and
# idempotent. Outside a Git repository, for example in a source archive, it does nothing; in a worktree
# it installs into the hooks of the main repository, which Git shares between worktrees.

set -eu

hooks=$(git rev-parse --git-path hooks 2>/dev/null) || exit 0
if [ -n "$(git config core.hooksPath || true)" ]; then
  echo "core.hooksPath is set: copy scripts/pre-commit to $hooks to format commits" >&2
  exit 0
fi
mkdir -p "$hooks"
if ! cmp -s scripts/pre-commit "$hooks/pre-commit"; then
  cp scripts/pre-commit "$hooks/pre-commit"
  chmod +x "$hooks/pre-commit"
fi
