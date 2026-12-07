package dev.jagt.orchestrator.service.turn;

import org.springframework.stereotype.Component;

/** The doors a caller relaying a step uses with the standing it read. */
@Component
public record StepDoors(StepRelay relay, StepStanding standing) {}
