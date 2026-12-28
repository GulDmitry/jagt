package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.declared.LoopBreakerConfig;
import dev.jagt.orchestrator.config.declared.SandboxConfig;
import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.review.AutoReviewConfig;
import dev.jagt.orchestrator.config.review.CodeReviewConfig;
import dev.jagt.orchestrator.config.session.AgentConfig;
import dev.jagt.orchestrator.config.session.AutoplanConfig;
import dev.jagt.orchestrator.config.session.DiagnoseConfig;
import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

class ConfigFileTest {

  static Stream<Arguments> probeIntervals() {
    return Stream.of(Arguments.of(null, 600), Arguments.of(300, 300));
  }

  @Nested
  class SectionReading {
    @Test
    void readsEverySectionTheHumanActuallyWrote() {
      String json =
          """
          {
            "viewer": { "session": "alt", "viewMode": "tab-per-task", "keepViewer": false },
            "agent": { "tiers": [ { "cli": "claude", "model": "sonnet", "effort": "medium" } ] }
          }
          """;

      ConfigFile config = new JsonMapper().readValue(json, ConfigFile.class);

      assertThat(config.viewer().session()).isEqualTo("alt");
      assertThat(config.viewer().sharedView()).isFalse();
      assertThat(config.viewer().keepViewerOrDefault()).isFalse();
      assertThat(config.agent().selection().tiers())
          .containsExactly(new Rung("claude", "sonnet", "medium"));
    }

    @Test
    void answersForSectionTheConfigFileNeverMentioned() {
      ConfigFile config = new JsonMapper().readValue("{}", ConfigFile.class);

      assertThat(config.codeReview().mrTitlePatternOrDefault()).isEqualTo("{ticket} {title}");
      assertThat(config.worktree().copyGlobsOrDefault()).containsExactly("**/.env");
    }

    @Test
    void keepsTheMrTitlePatternTheHumanWroteAndFallsBackWhereItIsBlank() {
      assertThat(
              CodeReviewConfig.defaults()
                  .withMrTitlePattern("[{ticket}] {title}")
                  .mrTitlePatternOrDefault())
          .isEqualTo("[{ticket}] {title}");
      assertThat(CodeReviewConfig.defaults().withMrTitlePattern(" ").mrTitlePatternOrDefault())
          .isEqualTo("{ticket} {title}");
    }

    @Test
    void keepsTheAutoplanAndSandboxSectionsTheHumanWroteAndDefaultsTheOthers() {
      AutoplanConfig autoplan = new AutoplanConfig(null, 12);
      SandboxConfig sandbox = SandboxConfig.defaults().withEnabled(false);

      AgentConfig agent = AgentConfig.defaults().withAutoplan(autoplan).withSandbox(sandbox);

      assertThat(agent.autoplanOrDefault()).isEqualTo(autoplan);
      assertThat(agent.sandboxOrDefault()).isEqualTo(sandbox);
      assertThat(AgentConfig.defaults().autoplanOrDefault()).isEqualTo(AutoplanConfig.defaults());
      assertThat(AgentConfig.defaults().sandboxOrDefault()).isEqualTo(SandboxConfig.defaults());
    }

    @Test
    void keepsTheDiagnoseSectionTheHumanWroteAndDefaultsOneTheyDidNot() {
      assertThat(AgentConfig.defaults().diagnoseOrDefault().enabledOrDefault()).isFalse();
      assertThat(
              AgentConfig.defaults()
                  .withDiagnose(new DiagnoseConfig(true))
                  .diagnoseOrDefault()
                  .enabledOrDefault())
          .isTrue();
    }
  }

  @Nested
  class TierAndModelChoice {
    @Test
    void startsTypeOnItsRoutedRungEvenWhenItIsTheLast() {
      AgentConfig written =
          AgentConfig.defaults()
              .withSelection(new AgentConfig.Models(null, null, java.util.Map.of("chore", 2)));

      assertThat(written.startRungFor("chore", 2)).isEqualTo(1);
    }

    @Test
    void takesTheTiersTheAgentOffersWhenNoneAreWritten() {
      AgentRuntime runtime = mock(AgentRuntime.class);
      when(runtime.models()).thenReturn(List.of("opus", "sonnet"));
      when(runtime.tiers()).thenReturn(List.of(new Rung("claude", "sonnet", "medium")));

      assertThat(AgentConfig.defaults().tiersFor(runtime))
          .containsExactly(new Rung("claude", "sonnet", "medium"));
    }

    @Test
    void takesTheWrittenTiersInPlaceOfTheAgentsOwn() {
      AgentRuntime runtime = mock(AgentRuntime.class);
      when(runtime.models()).thenReturn(List.of("opus", "sonnet"));
      when(runtime.tiers()).thenReturn(List.of(new Rung("claude", "sonnet", "medium")));
      AgentConfig written =
          AgentConfig.defaults()
              .withSelection(
                  new AgentConfig.Models(null, List.of(new Rung("claude", "opus", "high")), null));

      assertThat(written.tiersFor(runtime)).containsExactly(new Rung("claude", "opus", "high"));
    }

    @Test
    void offersNoTierWhenTheAgentCannotBeToldModel() {
      AgentRuntime runtime = mock(AgentRuntime.class);
      when(runtime.tiers()).thenReturn(List.of(new Rung("claude", "sonnet", "medium")));

      assertThat(AgentConfig.defaults().tiersFor(runtime)).isEmpty();
    }

    @Test
    void keepsTheWrittenLadderWhenTheRunningCliListsNoModels() {
      AgentRuntime runtime = mock(AgentRuntime.class);
      AgentConfig written =
          AgentConfig.defaults()
              .withSelection(
                  new AgentConfig.Models(null, List.of(new Rung("codex", "gpt", "")), null));

      assertThat(written.tiersFor(runtime)).containsExactly(new Rung("codex", "gpt", ""));
    }

    @Test
    void leavesAcceptanceOffWhereTheHumanWroteNone() {
      ConfigFile config = new JsonMapper().readValue("{}", ConfigFile.class);

      assertThat(config.role("acceptance").enabledOrDefault()).isFalse();
    }
  }

  @Nested
  class MasterAndPlanApprovals {
    @ParameterizedTest
    @EnumSource(MasterRight.class)
    void grantsTheMasterNoRightWhileItOnlyJudges(MasterRight right) {
      assertThat(ArbiterConfig.defaults().withMode("judge").may(right)).isFalse();
    }

    @Test
    void readsAnUnsetMasterModeAsOffWhereNoRuntimeDecidedTheDefault() {
      assertThat(ArbiterConfig.defaults().modeOrDefault()).isEqualTo(MasterMode.OFF);
    }

    @Test
    void keepsApprovingPlanTheHumansWhileNoStepIsNamedAsTheirs() {
      assertThat(ArbiterConfig.defaults().withMode("act").may(MasterRight.PLAN)).isFalse();
    }

    @Test
    void keepsEveryStepTheHumansWhenMineIsUnset() {
      assertThat(ArbiterConfig.defaults().withMode("act").may(MasterRight.SHIP)).isFalse();
    }
  }

  @Nested
  class AutoReviewTiming {
    @ParameterizedTest
    @CsvSource(
        value = {"null,24", "1,1", "48,48"},
        nullValues = "null")
    void resolvesHowManyHoursAnAutoReviewWindowStaysOpen(Integer configured, int expected) {
      assertThat(AutoReviewConfig.defaults().withWindowHours(configured).windowHoursOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,10", "1,1", "30,30"},
        nullValues = "null")
    void resolvesTheShortestWaitBetweenTwoAutoReviewPolls(Integer configured, int expected) {
      assertThat(
              AutoReviewConfig.defaults().withMinMinutes(configured).minIntervalMinutesOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,null,60", "null,300,300", "null,100,100", "100,300,300", "100,100,100"},
        nullValues = "null")
    void resolvesTheLongestWaitOnRequestOnlyReviewerMovesNeverBelowTheLongestPoll(
        Integer max, Integer waiting, int expected) {
      AutoReviewConfig review =
          AutoReviewConfig.defaults().withMaxMinutes(max).withWaitMaxMinutes(waiting);

      assertThat(review.waitingMaxIntervalMinutesOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,null,60", "100,null,100", "10,30,30", "10,10,10"},
        nullValues = "null")
    void resolvesTheLongestWaitBetweenTwoAutoReviewPollsNeverBelowTheShortest(
        Integer min, Integer max, int expected) {
      AutoReviewConfig review = AutoReviewConfig.defaults().withMinMinutes(min).withMaxMinutes(max);

      assertThat(review.maxIntervalMinutesOrDefault()).isEqualTo(expected);
    }
  }

  @Nested
  class LimitsAndCounts {
    @ParameterizedTest
    @MethodSource("dev.jagt.orchestrator.service.ConfigFileTest#probeIntervals")
    void resolvesHowOftenRunningSessionIsLookedAt(Integer configured, int expected) {
      AgentConfig agent = AgentConfig.defaults().withProbeSeconds(configured);

      assertThat(agent.probeSecondsOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,20", "1,1", "7,7"},
        nullValues = "null")
    void resolvesHowManyUnattendedMovesTaskMayMakeAnHour(Integer configured, int expected) {
      assertThat(LoopBreakerConfig.defaults().withPerHour(configured).perHourOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,20971520", "1,1048576", "5,5242880"},
        nullValues = "null")
    void resolvesHowManyBytesTheArchiveMayHold(Integer configured, long expected) {
      assertThat(new ArchiveConfig(configured, null).maxBytesOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,30", "1,1", "12,12"},
        nullValues = "null")
    void resolvesHowManyFilesAnAutoplanReads(Integer configured, int expected) {
      assertThat(new AutoplanConfig(null, configured).filesOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,3", "1,1", "19,19"},
        nullValues = "null")
    void resolvesHowManyRoundsOfOneStepMayRunBeforeTheTaskStops(Integer configured, int expected) {
      assertThat(LoopBreakerConfig.defaults().withRounds(configured).roundsOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,3", "1,1", "19,19"},
        nullValues = "null")
    void resolvesHowManyRoundsRunningMayResolveNoThreadBeforeTheTaskStops(
        Integer configured, int expected) {
      assertThat(
              LoopBreakerConfig.defaults().withStalledRounds(configured).stalledRoundsOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,4", "1,1", "9,9"},
        nullValues = "null")
    void resolvesHowManyShipsMayGoRoundBeforeTheTaskStops(Integer configured, int expected) {
      assertThat(LoopBreakerConfig.defaults().withShips(configured).shipsOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,20", "1,1", "45,45"},
        nullValues = "null")
    void resolvesHowManyMinutesConflictMayStandStill(Integer configured, long expectedMinutes) {
      assertThat(
              ConfigFile.defaults().withConflictStallMinutes(configured).conflictStallOrDefault())
          .isEqualTo(java.time.Duration.ofMinutes(expectedMinutes));
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,50", "1,1", "10,10"},
        nullValues = "null")
    void resolvesHowManyTasksMayBeOpen(Integer configured, int expected) {
      assertThat(
              ConfigFile.defaults()
                  .withSessions(new SessionsConfig(null, null, null, null, null, configured, null))
                  .maxTasksOrDefault())
          .isEqualTo(expected);
    }
  }

  @Nested
  class ReplyPosting {
    @Test
    void postsEveryDraftedReplyUnlessTheHumanSwitchedPostingOffOrFilteredByAuthor() {
      assertThat(CodeReviewConfig.defaults().shipPostsEveryDraft()).isTrue();
      assertThat(CodeReviewConfig.defaults().withPostReviewReplies(false).shipPostsEveryDraft())
          .isFalse();
      assertThat(
              CodeReviewConfig.defaults().withReplyAuthors(List.of("alice")).shipPostsEveryDraft())
          .isFalse();
    }

    @Test
    void repliesToEveryThreadAuthorWhereNoFilterIsWritten() {
      assertThat(CodeReviewConfig.defaults().reviewReplyAuthorsOrEmpty()).isEmpty();
      assertThat(
              CodeReviewConfig.defaults()
                  .withReplyAuthors(List.of("alice"))
                  .reviewReplyAuthorsOrEmpty())
          .containsExactly("alice");
    }

    @Test
    void sharedReviewBotsAreEmptyWhereNoneIsWrittenAndTheWrittenOnesElse() {
      assertThat(CodeReviewConfig.defaults().reviewBotsOrEmpty()).isEmpty();
      assertThat(new CodeReviewConfig(null, null, null, List.of("scanner")).reviewBotsOrEmpty())
          .containsExactly("scanner");
    }
  }

  @Nested
  class Judging {
    @Test
    void judgesByTheBriefTheHumanNamedAndOtherwiseByTheShippedOne() {
      assertThat(ArbiterConfig.defaults().withBrief("my-brief.md").briefOrDefault())
          .isEqualTo("my-brief.md");
      assertThat(ArbiterConfig.defaults().withBrief(" ").briefOrDefault())
          .isEqualTo("roles/master/brief.md");
    }
  }

  @Nested
  class SessionAndCacheTiming {
    @ParameterizedTest
    @CsvSource({",PT1H", "1h,PT1H", "2h,PT2H", "90m,PT1H30M", "0,PT0S", "nonsense,PT1H"})
    void resolvesHowLongAnIdleSessionKeepsItsCache(String written, Duration expected) {
      assertThat(AgentConfig.defaults().withCacheLifetime(written).cacheLifetimeOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({",150000", "80000,80000", "0,0"})
    void resolvesHowMuchContextSessionMayHoldBeforePromptGoesToFreshOne(
        Integer written, int expected) {
      AgentConfig agent =
          AgentConfig.defaults()
              .withCadence(
                  new AgentConfig.Cadence(null, null, null, null, null, null, written, null));
      assertThat(agent.contextLimitOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({",PT30M", "10m,PT10M", "0,PT0S"})
    void resolvesHowStaleTheNotesMayGetAtTurnEnd(String written, Duration expected) {
      assertThat(AgentConfig.defaults().withNotesEvery(written).notesEveryOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({",PT1H", "20m,PT20M", "0,PT0S", "nonsense,PT1H"})
    void resolvesHowLongCommandRunsWithNoSignBeforeItIsQuiet(String written, Duration expected) {
      AgentConfig agent =
          AgentConfig.defaults()
              .withCadence(
                  new AgentConfig.Cadence(null, null, null, null, null, written, null, null));
      assertThat(agent.commandHangOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({",PT0.7S", "2s,PT2S", "0,PT0S", "nonsense,PT0.7S"})
    void resolvesHowLongNudgeSitsBeforeEnterIsPressedAgain(String written, Duration expected) {
      AgentConfig agent =
          AgentConfig.defaults()
              .withCadence(
                  new AgentConfig.Cadence(null, null, null, written, null, null, null, null));
      assertThat(agent.submitWaitOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({",PT1S", "3s,PT3S", "0,PT0S", "nonsense,PT1S"})
    void resolvesHowOftenNudgeLooksAtWindowTheHumanTypesIn(String written, Duration expected) {
      AgentConfig agent =
          AgentConfig.defaults()
              .withCadence(
                  new AgentConfig.Cadence(null, null, null, null, written, null, null, null));
      assertThat(agent.draftPollOrDefault()).isEqualTo(expected);
    }
  }

  @Nested
  class CodeHostFallbacks {
    @ParameterizedTest
    @CsvSource(
        nullValues = "NULL",
        value = {
          "NULL, none, true",
          "gitlab, none, true",
          "none, github, false",
          "none, NULL, true",
          "none, ' ', true",
          "NULL, NULL, false",
          "gitlab, NULL, false"
        })
    void hasNoCodeHostWhereTheProjectsOwnKeyOrElseTheOrchestratorsSaysNone(
        String root, String own, boolean none) {
      ConfigFile config =
          ConfigFile.defaults()
              .withCodeHost(root)
              .withProjects(
                  java.util.Map.of(
                      "demo",
                      new dev.jagt.orchestrator.task.repo.ProjectConfig(
                          new dev.jagt.orchestrator.task.repo.ProjectConfig.Repository(
                              "/repo", List.of(), null, List.of(), List.of(), null, null, null),
                          new dev.jagt.orchestrator.task.repo.ProjectConfig.Branches(
                              "origin/main", "dev", null, Map.of()),
                          new dev.jagt.orchestrator.task.repo.ProjectConfig.CodeHost(
                              own,
                              dev.jagt.orchestrator.task.repo.ProjectConfig.Naming.NONE,
                              List.of(),
                              List.of(),
                              List.of(),
                              dev.jagt.orchestrator.task.repo.ProjectConfig.Writes.NONE,
                              List.of(),
                              dev.jagt.orchestrator.task.repo.ProjectConfig.Review.NONE),
                          new dev.jagt.orchestrator.task.repo.ProjectConfig.Verify(
                              List.of(), null, List.of()),
                          new dev.jagt.orchestrator.task.repo.ProjectConfig.Setup(
                              List.of(),
                              null,
                              List.of(),
                              List.of(),
                              null,
                              dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies.NONE,
                              List.of(),
                              null))));

      assertThat(config.hasNoCodeHost("demo")).isEqualTo(none);
    }

    @Test
    void hasNoCodeHostWhereTheProjectHasNoRemote() {
      ConfigFile config =
          ConfigFile.defaults()
              .withCodeHost("gitlab")
              .withProjects(
                  java.util.Map.of(
                      "demo", projectConfig().withBaseBranch("main").withRemote("none").build()));

      assertThat(config.hasNoCodeHost("demo")).isTrue();
    }
  }
}
