package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.task.turn.Step;
import java.time.Clock;
import java.util.HashSet;
import java.util.Set;

/** What every part of the Claude runtime reads: the brief, the CLI's settings, the host. */
public record ClaudeContext(
    SessionBrief brief,
    ClaudeProperties claude,
    ClaudeEndpoints endpoints,
    Clock clock,
    HostMachine host) {

  /** The lines jagt typed into a session: the given ones and the brief's start and revive lines. */
  public Set<String> withBriefLines(Set<String> typedByJagt) {
    Set<String> cut = new HashSet<>(typedByJagt);
    cut.add(brief.line(Step.START));
    cut.add(brief.line(Step.REVIVE));
    return cut;
  }
}
