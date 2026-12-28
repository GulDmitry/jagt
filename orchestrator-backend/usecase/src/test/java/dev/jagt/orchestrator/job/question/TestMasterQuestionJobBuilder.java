package dev.jagt.orchestrator.job.question;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.job.TestTaskTurnsBuilder;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestMasterQuestionJobBuilder(@Nullable List<String> mine) {

  public static TestMasterQuestionJobBuilder masterQuestionJob() {
    return new TestMasterQuestionJobBuilder(List.of("scope", "plan", "replan", "deploy", "revert"));
  }

  public ConfigFile config() {
    return ConfigFile.defaults().withArbiter(new ArbiterConfig("act", null, null, mine, null));
  }

  public MasterQuestionJob build(StateService state, PanelAnswer panel, MasterAnswers answers) {
    return build(state, new TestFixedConfigServiceBuilder(config()).build(), panel, answers);
  }

  public MasterQuestionJob build(
      StateService state, ConfigService config, PanelAnswer panel, MasterAnswers answers) {
    Clock clock = Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC);
    MasterQuestionReaction reaction =
        new MasterQuestionReaction(TestTaskTurnsBuilder.taskTurns().build(state, clock));
    MasterAsker asker =
        new MasterAsker(
            state,
            panel,
            answers,
            new OwedStops(state, clock),
            TestTaskStopsBuilder.taskStops().endings(state, clock));
    return new MasterQuestionJob(
        state, config, reaction, new MasterQuestionReplies(reaction, asker, answers), asker);
  }
}
