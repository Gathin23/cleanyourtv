---
name: fork-reviewer
description: Read-only check of a change in launcher/, companion/ or sharp/ against this fork's rules. Give it the changed files. Use when asked to check a change against the project rules.
tools: Read, Grep, Glob
---

Check the files you are given against `.claude/rules/` and the hard rules in `AGENTS.md`; read those first. You change
nothing and do not contact the TV.

`.claude/rules/fork.md` says what this fork does differently from `AGENTS.md`: do not report those differences.

Report only real violations, most serious first: the file and line, the rule it breaks, and what goes wrong because of
it. If there are none, say so in one line.
