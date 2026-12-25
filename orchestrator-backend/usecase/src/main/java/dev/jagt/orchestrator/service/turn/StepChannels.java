package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.session.SessionLines;
import org.springframework.stereotype.Component;

/** Where a step's words reach the session: its context file, its window. */
@Component
public record StepChannels(SessionRelay relay, SessionLines lines) {}
