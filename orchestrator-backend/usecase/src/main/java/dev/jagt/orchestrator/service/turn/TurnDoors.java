package dev.jagt.orchestrator.service.turn;

import org.springframework.stereotype.Component;

/** The doors to a task's turn and the marks it carries, for a caller using both. */
@Component
public record TurnDoors(TaskTurns turns, TurnMarks marks) {}
