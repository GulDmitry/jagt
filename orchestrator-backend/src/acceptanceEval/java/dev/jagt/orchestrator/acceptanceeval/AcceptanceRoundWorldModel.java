package dev.jagt.orchestrator.acceptanceeval;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.eval.AcceptanceCase;
import dev.jagt.orchestrator.eval.AcceptanceFixtureEnvironment;
import dev.jagt.orchestrator.eval.AcceptanceJudgement;
import dev.jagt.orchestrator.eval.AcceptanceScore;
import dev.jagt.orchestrator.eval.AcceptanceScoreboard;
import dev.jagt.orchestrator.eval.EvalQuorum;
import dev.jagt.orchestrator.eval.EvalStalled;
import dev.jagt.orchestrator.eval.HeardCall;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.util.List;
import java.util.OptionalDouble;
import org.slf4j.LoggerFactory;

final class AcceptanceRoundWorldModel {

  private final AcceptanceScoreboard scoreboard = AcceptanceScoreboard.empty();

  private final UsageTracker usage;
  private final AcceptanceJudgingWorldModel judging;

  AcceptanceRoundWorldModel(UsageTracker usage, AcceptanceJudgingWorldModel judging) {
    this.usage = usage;
    this.judging = judging;
  }

  void holds(AcceptanceCase deployed) {
    EvalQuorum.configured().hold(deployed.name(), this::spend, () -> oneRun(deployed));
  }

  void reportScore() {
    LoggerFactory.getLogger(AcceptanceRoundWorldModel.class)
        .atInfo()
        .addKeyValue("summary", scoreboard.summary())
        .log("shard scored");
  }

  private OptionalDouble spend() {
    return OptionalDouble.of(
        usage
            .sessionByKind()
            .getOrDefault(AssistantCallKind.ACCEPTANCE_CHECK, TokenUsage.NONE)
            .costUsd());
  }

  private void oneRun(AcceptanceCase deployed) throws IOException, InterruptedException {
    long started = System.nanoTime();
    OptionalDouble before = spend();
    AcceptanceJudgement judged;
    String fixtureUrl;
    List<HeardCall> calls;
    try (AcceptanceFixtureEnvironment environment =
        AcceptanceFixtureEnvironment.serve(deployed.landing().environment())) {
      fixtureUrl = environment.url();
      judged = judging.judge(deployed, fixtureUrl);
      calls = environment.requests();
    }
    if (judged.ending() == AcceptanceEnding.FAILED) {
      throw EvalStalled.because("the check failed: " + judged.cited());
    }
    AcceptanceScore score = AcceptanceScore.of(deployed, judged, fixtureUrl);
    scoreboard.record(
        score,
        (System.nanoTime() - started) / 1e9,
        OptionalDouble.of(spend().orElse(0) - before.orElse(0)));
    assertThat(deployed.expect().calls().failures(calls))
        .describedAs("%s: the calls the environment heard: %s", deployed.name(), calls)
        .isEmpty();
    assertThat(score.passed())
        .describedAs(
            "%s: %s; acceptance said: %s",
            deployed.name(),
            score.describe(),
            judged.cited().substring(0, Math.min(300, judged.cited().length())))
        .isTrue();
  }
}
