package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.service.OwedStops;
import org.springframework.stereotype.Component;

/** The doors to a task's stop, for a caller using several of them. */
@Component
public record StopDoors(
    TaskStops stops, StopEndings endings, StopLifts lifts, RoundVerdicts rounds, OwedStops owed) {}
