# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

The guide for every coding agent in this repo is AGENTS.md, imported below. What it does not cover, this private fork,
is in `.claude/`:

| Folder | Holds | Loaded |
|---|---|---|
| `.claude/rules/` | `fork.md`: what this fork is and must never do | always |
| | `architecture.md`, `prayer-app.md`, `texts.md`: how the two apps work | when a file they cover is opened |
| `.claude/skills/` | `build-and-test`, `sharp-tv`: the Windows commands | when the task needs them |
| `.claude/agents/` | `fork-reviewer`: checks a change against the rules | when asked for |

New guidance goes into the file it belongs to, not here.

@AGENTS.md
