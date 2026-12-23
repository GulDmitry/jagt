package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.job.TestTaskTurnsBuilder;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestMasterAnswerJobBuilder(@Nullable List<String> mine) {

  public static TestMasterAnswerJobBuilder masterAnswerJob() {
    return new TestMasterAnswerJobBuilder(null);
  }

  public ConfigFile config() {
    return ConfigFile.defaults()
        .withArbiter(new ConfigFile.ArbiterConfig("act", null, null, mine, null));
  }

  public MasterAnswerJob build(StateService state, PanelAnswer panel, MasterAnswers answers) {
    return build(state, new TestFixedConfigServiceBuilder(config()).build(), panel, answers);
  }

  public MasterAnswerJob build(
      StateService state, ConfigService config, PanelAnswer panel, MasterAnswers answers) {
    return new MasterAnswerJob(
        state,
        config,
        new MasterAsker(state, panel, answers),
        answers,
        TestTaskTurnsBuilder.taskTurns()
            .build(state, Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC)));
  }
}
