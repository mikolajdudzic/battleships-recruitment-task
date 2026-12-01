#!/usr/bin/env bash
# PostToolUse hook (Edit|Write|MultiEdit): formats the project with ktlint right after
# the agent edits a Kotlin file, so style problems show up immediately instead of in CI.
#
# - Auto-fixable violations are fixed in place (`ktlintFormat`).
# - Violations ktlint cannot fix make the hook exit 2, which feeds the output back to the agent.
# - Anything that is not a Kotlin file, and the organiser's contract (tournament/api), is skipped.
set -uo pipefail

file=$(jq -r '.tool_input.file_path // empty')

case "$file" in
  *.kt | *.kts) ;;
  *) exit 0 ;;
esac

# Bot.kt is the tournament contract and must stay byte-for-byte untouched (see CLAUDE.md).
case "$file" in
  */jd/mg/ships/tournament/api/*) exit 0 ;;
esac

cd "${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel)}" || exit 0

if ! output=$(./gradlew ktlintFormat -q --console=plain 2>&1); then
  {
    echo "ktlintFormat found violations it cannot fix automatically (after editing ${file}):"
    # The Gradle output only points at report files; print the actual violations from them.
    echo "$output" | grep -oE '/[^ ]+/build/reports/ktlint/[^ ]+\.txt' | sort -u | xargs -r cat | sed 's/\x1b\[[0-9;]*m//g' | head -n 40
  } >&2
  exit 2
fi
