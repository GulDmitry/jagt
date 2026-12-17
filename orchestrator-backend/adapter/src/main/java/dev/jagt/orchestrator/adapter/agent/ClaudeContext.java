package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.time.Clock;

/** What every part of the Claude runtime reads: the brief, the CLI's settings, the host. */
public record ClaudeContext(
    SessionBrief brief,
    ClaudeProperties claude,
    ClaudeEndpoints endpoints,
    Clock clock,
    HostMachine host) {}
