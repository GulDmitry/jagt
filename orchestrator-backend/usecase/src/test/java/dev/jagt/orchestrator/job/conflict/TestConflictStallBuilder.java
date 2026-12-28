package dev.jagt.orchestrator.job.conflict;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.job.TestTaskTurnsBuilder;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import java.time.Clock;
import java.util.List;
import lombok.With;

@With
public record TestConflictStallBuilder(String masterMode) {

  public static TestConflictStallBuilder conflictStall() {
    return new TestConflictStallBuilder("off");
  }

  public ConfigFile config() {
    return ConfigFile.defaults()
        .withArbiter(new ArbiterConfig(masterMode, null, null, List.of(), null));
  }

  public ConflictStall build(
      StateService state, ConfigService config, Clock clock, DowntimeRecord downtimes) {
    return new ConflictStall(
        state, config, clock, TestTaskTurnsBuilder.taskTurns().build(state, clock), downtimes);
  }
}
