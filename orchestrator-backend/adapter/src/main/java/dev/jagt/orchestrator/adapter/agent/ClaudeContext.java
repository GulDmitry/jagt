package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.role.SessionBrief;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** What every part of the Claude runtime reads: the brief, the CLI's settings, the host. */
@Component
@ConditionalOnProperty(
    name = "orchestrator.agent.cli",
    havingValue = "claude",
    matchIfMissing = true)
record ClaudeContext(
    SessionBrief brief,
    ClaudeProperties claude,
    ClaudeEndpoints endpoints,
    Clock clock,
    HostMachine host) {}
