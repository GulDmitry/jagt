# 0330 — A command in flight is found in the process tree

[← decisions](README.md) · spec: [`session-host`](../../openspec/specs/session-host/spec.md) · on [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-24.

## Context

- A tool use signs life when it starts; a shell command running for 20 minutes then reads as silence.
- The agent's own helpers (MCP and language servers) are children of the same process and live as long as the session.

## Decision

- The probe asks the host seam (`WindowScreen.agentCommand`) for the processes below the agent that started after its last sign.
  Helpers start earlier, so they are no command.
- Only a session whose turn began and holds no halt is asked: before its first prompt the helpers start too, and a command left
  running after a turn ended is no tool.
- The command is named by its oldest leaf's executable and never its arguments, which can hold a secret.
- Its exit counts as a sign of life; a command with no sign for `agent.commandHang` is quiet, so a hung one still reaches the human.
- The read joins `SessionSign.Read`, the one sign that decides quiet, never a second sign.

## Rejected

- Naming the command line: it reaches a card, a log and a notification.
- A new sign type: `SessionRegions` charts the quiet from `Read`, so two signs would split one verdict.

## Reopen when

- A CLI with no turn-start hook needs the command read: its `workStartedAt` stays 0, so none is read.
- A helper starts after a sign and runs long, and its hang line misleads.
