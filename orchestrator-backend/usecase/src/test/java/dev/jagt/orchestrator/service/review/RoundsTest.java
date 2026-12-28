package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachHold;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class RoundsTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final ConfigService configService = mock(ConfigService.class);
  private final Rounds rounds =
      new Rounds(
          configService,
          _ -> false,
          new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
          _ -> null,
          new Checkers(new TaskChart(Composition.builtIn())));

  @Test
  void theMasterReadsHandBackItHasNotReadYetWhileItRuns() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    var round =
        rounds.of(
            task,
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null)));

    assertThat(round.arbiterReading()).isTrue();
  }

  @Test
  void nobodyReadsHandBackBeforeTheHumanWhileTheMasterIsOff() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    var round =
        rounds.of(
            task,
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("off", null, null, null, null)));

    assertThat(round.arbiterReading()).isFalse();
  }

  @Test
  void theMasterNoLongerReadsHandBackItHasAlreadyJudged() {
    TaskState task =
        REDUCER
            .standIn()
            .arbiterSealed(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build(),
                "fingerprint",
                0);

    var round =
        rounds.of(
            task,
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null)));

    assertThat(round.arbiterReading()).isFalse();
  }

  @Test
  void theMasterReadsTheHandBackAgainWhereTheVerdictFileIsGone() {
    TaskState task =
        REDUCER
            .standIn()
            .arbiterVerdictGone(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
                    .work(wb -> wb.master(Master.defaults().withSeal("fingerprint", 0)))
                    .build());

    var round =
        rounds.of(
            task,
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null)));

    assertThat(round.arbiterReading()).isTrue();
  }

  @Test
  void theMasterHasJudgedNothingWhileItIsOff() {
    TaskState task =
        REDUCER
            .standIn()
            .arbiterSealed(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build(),
                "fingerprint",
                0);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("off", null, null, null, null)));

    assertThat(rounds.judged(task)).isFalse();
  }

  @Test
  void offersTheDeployWhereTheWorkStandsPushedWithNoRequest() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    var round =
        new Rounds(
                configService,
                standing -> Objects.equals(standing, task),
                new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
                _ -> null,
                new Checkers(new TaskChart(Composition.builtIn())))
            .of(task, ConfigFile.defaults());

    assertThat(round.requestless()).isTrue();
  }

  @Test
  void theMasterActsOnTaskItStandsInForAndOnNoneItLeft() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(
                    new ConfigFile.ArbiterConfig(
                        "act",
                        null,
                        null,
                        List.of("scope", "plan", "replan", "deploy", "revert"),
                        null)));
    TaskState standsIn = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState left =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.master(Master.defaults().withLeft("deploy")))
            .build();

    assertThat(rounds.at(standsIn).running()).isTrue();
    assertThat(rounds.at(left).running()).isFalse();
  }

  @Test
  void roundCarriesWhatHoldsTheSessionBack() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build();
    Rounds held =
        new Rounds(
            configService,
            _ -> false,
            new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
            _ -> "credential check fails",
            new Checkers(new TaskChart(Composition.builtIn())));

    assertThat(held.of(task, ConfigFile.defaults()).reach().sessionHeld())
        .isEqualTo("credential check fails");
  }

  @Test
  void roundCarriesTheLostReachTheTasksCodeHostWaitsOn() {
    ReachLedger ledger = new ReachLedger();
    ledger.lost(new ReachLost("gh", "git.example.test", List.of(), "token rejected"));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(
                List.of(new TaskRepo("proj", "/wt", "https://git.example.test/team/app.git", null)))
            .build();
    Rounds waiting =
        new Rounds(
            configService,
            _ -> false,
            new ReachOffers(() -> false, () -> false, new ReachHold(ledger), Facts.Host::defaults),
            _ -> null,
            new Checkers(new TaskChart(Composition.builtIn())));

    assertThat(waiting.of(task, ConfigFile.defaults()).reach().waitsOn())
        .isEqualTo("gh at git.example.test: token rejected");
  }
}
