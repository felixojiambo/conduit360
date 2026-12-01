# UNIT-<n> <short title>

Governing context: CLAUDE.md (repo root). Branch: `<type>/<scope-description>`, cut by
the agent from an up to date `main`. Depends on: <UNIT-x merged | nothing>.

## Rules for every unit

- One unit fits one agent session-day. Larger work is split into more units before it
  starts.
- The agent works closed loop: implement, run the gates, read the result from the bottom,
  fix, repeat. It never hands a red gate to the human.
- The agent opens the PR itself (`gh pr create`) following the CLAUDE.md standing git
  rule. If `gh` is unavailable it pushes the branch and puts the PR title and description
  in the report.
- The PR description states the unit and the gate results, in at most 200 characters.
- Every unit that introduces a new behavior class also adds its gate (an ArchUnit rule in
  `ArchitectureLawsTest`, a grep gate in `scripts/verify-gates.ps1`, a test, or a smoke
  step in `scripts/verify-local.ps1`).
- A gate that finds a real violation is never weakened. ArchUnit: `@Disabled` naming the
  follow-up unit. Grep: allowlist that exact file and line, naming the follow-up unit.
  Follow-up units take the next free number in `docs/work`.

## Goal

<What exists when this unit is done and why it matters. One or two paragraphs.>

## Acceptance

Every item must be true and mechanically demonstrated.

[ ] A1. <criterion>
[ ] A2. <criterion>
[ ] GREEN. `powershell -File scripts\verify-local.ps1` exits 0 and prints
    `VERIFY-LOCAL: GREEN` as its final line. The suite only grows. The working tree is
    clean. The branch is pushed and the PR is open.

## Constraints

- Strict ASCII. No secrets. No TODOs.
- <unit-specific constraints: modules allowed to change, dependencies allowed>

## Verification

- `powershell -File scripts\verify-gates.ps1`
- `.\mvnw.cmd clean verify` (every module SUCCESS plus BUILD SUCCESS)
- `powershell -File scripts\verify-local.ps1`
- <unit-specific proofs: tests by name, smoke steps, negative controls>

## Out of scope

- <what this unit must not touch>
