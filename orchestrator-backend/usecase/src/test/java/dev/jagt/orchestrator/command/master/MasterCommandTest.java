package dev.jagt.orchestrator.command.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.master.MasterBriefs;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class MasterCommandTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final MasterRecord record = mock(MasterRecord.class);
  private final UsageTracker usage = mock(UsageTracker.class);
  private final OrchestratorPaths paths =
      new OrchestratorPaths(
          OrchestratorProperties.defaults().withRoot("/root"), FakeHost.machine());
  private final MasterBriefs briefs = new MasterBriefs(paths, new SessionBrief(paths));
  private ConfigFile.ArbiterConfig master =
      new ConfigFile.ArbiterConfig("judge", null, null, null, null);
  private MasterRecord.Seen seen = new MasterRecord.Seen(0, 0, 0, 0, 0, 0);
  private MasterCommand command;

  @BeforeEach
  void masterJudgesAndHasSeenNothing() {
    when(configService.load()).thenAnswer(_ -> ConfigFile.defaults().withArbiter(master));
    when(record.seen()).thenAnswer(_ -> seen);
    command = new MasterCommand(configService, usage, record, briefs);
  }

  @Nested
  class MasterStatusText {
    @Test
    void saysHowToTurnItOnWhileTheMasterIsOff() {
      master = new ConfigFile.ArbiterConfig("off", null, null, null, null);

      String report = command.run("");

      assertThat(report)
          .isEqualTo("master: off. To turn it on, set `orchestrator.roles.master.mode` to judge.");
    }

    @Test
    void saysJudgingMasterReadsAndPressesNothing() {

      String report = command.run("");

      assertThat(report)
          .contains("master: judge — it reads and writes what it found; it presses nothing.");
    }

    @Test
    void saysAnActingMasterPressesTheButtonYouWould() {
      master = new ConfigFile.ArbiterConfig("act", null, null, null, null);

      String report = command.run("");

      assertThat(report).contains("master: act — it also presses the button you would have.");
    }

    @Test
    void saysYouKeptNothingBeyondTheStepsNoMasterHolds() {
      master = new ConfigFile.ArbiterConfig("act", null, null, List.of(), null);

      String report = command.run("");

      assertThat(report)
          .contains("\n  yours:     nothing — every step but `sweep`, `revert` and `done`");
    }
  }

  @Nested
  class MasterModelAndBrief {
    @Test
    void namesTheBriefItJudgesBy() {

      String report = command.run("");

      assertThat(report).contains("judges by: /root/roles/master/brief.md");
    }

    @Test
    void namesTheModelTheMasterWasGiven() {
      master = new ConfigFile.ArbiterConfig("judge", null, "opus", null, null);

      String report = command.run("");

      assertThat(report).contains("\n  model:     opus");
    }

    @Test
    void saysTheModelIsInheritedWhereNoneWasGiven() {

      String report = command.run("");

      assertThat(report).contains("\n  model:     inherited from the agent CLI");
    }
  }

  @Nested
  class MasterStepsAndRounds {
    @Test
    void listsTheStepsYouKeptForYourself() {
      master = new ConfigFile.ArbiterConfig("act", null, null, List.of("ship", "deploy"), null);

      String report = command.run("");

      assertThat(report).contains("\n  yours:     ship, deploy");
    }

    @Test
    void staysSilentAboutWhatItJudgedBeforeItJudgedAnything() {

      String report = command.run("");

      assertThat(report).doesNotContain("judged:");
    }

    @Test
    void saysYouDidTheSameWithEveryRoundItJudged() {
      seen = new MasterRecord.Seen(3, 2, 1, 0, 0, 0);

      String report = command.run("");

      assertThat(report)
          .contains(
              "\n"
                  + "  judged:    3 finished, 2 passed, 1 asked you — and you did the same with"
                  + " every one");
    }

    @Test
    void countsHowYouDifferedFromWhatItJudged() {
      seen = new MasterRecord.Seen(5, 3, 0, 1, 1, 2);

      String report = command.run("");

      assertThat(report)
          .contains(
              "\n  judged:    5 finished, 3 passed; you differed on 4 (1 passed and never deployed,"
                  + " 1 passed and reverted, 2 failed and deployed)");
    }
  }

  @Nested
  class MasterLessonsAndCost {
    @Test
    void offersLessonForTheTaskYouRevertedAfterItPassed() {
      seen = new MasterRecord.Seen(1, 1, 0, 0, 1, 0);
      when(record.latestDisagreement())
          .thenReturn(Optional.of(new MasterRecord.Disagreement("ABC-42", true)));

      String report = command.run("");

      assertThat(report)
          .contains(
              "\n  lesson:    ABC-42 passed, then you reverted it — to teach the Master, run"
                  + " /master-lesson with its master-review.md, what you said and why");
    }

    @Test
    void totalsWhatTheReviewCostSinceJagtStarted() {
      when(usage.sessionByKind())
          .thenReturn(
              Map.of(AssistantCallKind.MASTER_REVIEW, new TokenUsage(2, 1000, 0, 500, 1.25)));

      String report = command.run("");

      assertThat(report).contains("\n  spent:     1.5k tokens, $1.25 since jagt started");
    }

    @Test
    void showsWhatTheReviewCostAsLowerBoundWhenAnUnpricedModelAnswered() {
      when(usage.sessionByKind())
          .thenReturn(
              Map.of(
                  AssistantCallKind.MASTER_REVIEW,
                  TokenUsage.ofCall(1000, 0, 500, 1.25)
                      .plus(TokenUsage.ofUnpricedCall(10, 0, 10))));

      String report = command.run("");

      assertThat(report).contains("tokens, ≥ $1.25 since jagt started");
    }
  }
}
