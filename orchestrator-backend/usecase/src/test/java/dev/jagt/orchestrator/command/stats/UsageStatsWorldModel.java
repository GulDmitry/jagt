package dev.jagt.orchestrator.command.stats;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.service.usage.UsageLedger;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

record UsageStatsWorldModel(
    FinishedTasks finished, StateService state, UsageTracker tracker, UsageStatsRenderer renderer) {

  static UsageStatsWorldModel of(Path root, long now) {
    FinishedTasks finished = mock(FinishedTasks.class);
    StateService state = stateService().withRoot(root).build();
    UsageTracker tracker = new UsageTracker(state, mock(UsageLedger.class));
    UsageLimits limits = new UsageLimits(Optional.empty());
    Clock clock = new FakeClock(Instant.ofEpochMilli(now));
    return new UsageStatsWorldModel(
        finished,
        state,
        tracker,
        new UsageStatsRenderer(tracker, limits, new CostLines(finished, limits, clock)));
  }
}
