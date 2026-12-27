package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.ConfigFile.AgentConfig;
import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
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
              ConfigFile.CodeReviewConfig.defaults()
                  .withMrTitlePattern("[{ticket}] {title}")
                  .mrTitlePatternOrDefault())
          .isEqualTo("[{ticket}] {title}");
      assertThat(
              ConfigFile.CodeReviewConfig.defaults()
                  .withMrTitlePattern(" ")
                  .mrTitlePatternOrDefault())
          .isEqualTo("{ticket} {title}");
    }

    @Test
    void keepsTheAutoplanAndSandboxSectionsTheHumanWroteAndDefaultsTheOthers() {
      AutoplanConfig autoplan = new AutoplanConfig(null, 12);
      ConfigFile.SandboxConfig sandbox = ConfigFile.SandboxConfig.defaults().withEnabled(false);

      AgentConfig agent = AgentConfig.defaults().withAutoplan(autoplan).withSandbox(sandbox);

      assertThat(agent.autoplanOrDefault()).isEqualTo(autoplan);
      assertThat(agent.sandboxOrDefault()).isEqualTo(sandbox);
      assertThat(AgentConfig.defaults().autoplanOrDefault()).isEqualTo(AutoplanConfig.defaults());
      assertThat(AgentConfig.defaults().sandboxOrDefault())
          .isEqualTo(ConfigFile.SandboxConfig.defaults());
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
    void keepsScopeBothPlansAndTheDeployTheHumansWhenNoStepIsNamedAsTheirs() {
      assertThat(ArbiterConfig.defaults().mineOrDefault())
          .containsExactly("scope", "plan", "replan", "deploy", "revert");
    }
  }

  @Nested
  class AutoReviewTiming {
    @ParameterizedTest
    @CsvSource(
        value = {"null,24", "1,1", "48,48"},
        nullValues = "null")
    void resolvesHowManyHoursAnAutoReviewWindowStaysOpen(Integer configured, int expected) {
      assertThat(
              ConfigFile.AutoReviewConfig.defaults()
                  .withWindowHours(configured)
                  .windowHoursOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,10", "1,1", "30,30"},
        nullValues = "null")
    void resolvesTheShortestWaitBetweenTwoAutoReviewPolls(Integer configured, int expected) {
      assertThat(
              ConfigFile.AutoReviewConfig.defaults()
                  .withMinMinutes(configured)
                  .minIntervalMinutesOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,null,60", "null,300,300", "null,100,100", "100,300,300", "100,100,100"},
        nullValues = "null")
    void resolvesTheLongestWaitOnRequestOnlyReviewerMovesNeverBelowTheLongestPoll(
        Integer max, Integer waiting, int expected) {
      ConfigFile.AutoReviewConfig review =
          ConfigFile.AutoReviewConfig.defaults().withMaxMinutes(max).withWaitMaxMinutes(waiting);

      assertThat(review.waitingMaxIntervalMinutesOrDefault()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,null,60", "100,null,100", "10,30,30", "10,10,10"},
        nullValues = "null")
    void resolvesTheLongestWaitBetweenTwoAutoReviewPollsNeverBelowTheShortest(
        Integer min, Integer max, int expected) {
      ConfigFile.AutoReviewConfig review =
          ConfigFile.AutoReviewConfig.defaults().withMinMinutes(min).withMaxMinutes(max);

      assertThat(review.maxIntervalMinutesOrDefault()).isEqualTo(expected);
    }
  }

  @Nested
  class TrackerEvents {
    @Test
    void readsTheTransitionTheCommentAndTheModeOfConfiguredEvent() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  """
                  {"tracker":{"events":{"requestOpened":{"transition":"In Review",\
                  "comment":"Opened: {link}","mode":"post"}}}}\
                  """,
                  ConfigFile.class);

      assertThat(config.tracker().events())
          .containsExactly(
              Map.entry(
                  "requestOpened",
                  new ConfigFile.TrackerConfig.Event("In Review", "Opened: {link}", "post")));
    }

    @Test
    void holdsNoEventWhereNobodyConfiguredOne() {

      assertThat(ConfigFile.TrackerConfig.defaults().events()).isNull();
    }
  }

  @Nested
  class TrackerPolling {
    @ParameterizedTest
    @CsvSource(
        value = {"null,10", "1,1", "5,5"},
        nullValues = "null")
    void resolvesHowOftenTheTrackerIsPolled(Integer configured, int expected) {
      assertThat(
              ConfigFile.TrackerConfig.defaults()
                  .withEveryMinutes(configured)
                  .everyMinutesOrDefault())
          .isEqualTo(expected);
    }

    @Test
    void readsNoCriteriaFieldWhereNoneIsConfigured() {
      assertThat(ConfigFile.TrackerConfig.defaults().criteriaFieldOrBlank()).isEmpty();
    }

    @Test
    void namesTheConfiguredCriteriaFieldWithoutItsSurroundingSpaces() {
      ConfigFile.TrackerConfig tracker =
          new ConfigFile.TrackerConfig(
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              " Acceptance Criteria ",
              null,
              null,
              null,
              null);

      assertThat(tracker.criteriaFieldOrBlank()).isEqualTo("Acceptance Criteria");
    }

    @Test
    void takesWorkFromEveryTrackerProjectWhereNoneIsNamed() {
      assertThat(ConfigFile.TrackerConfig.defaults().projectsOrAll()).isEmpty();
    }

    @Test
    void takesWorkOnlyFromTheTrackerProjectsNamedLeavingOutBlankOnes() {
      ConfigFile.TrackerConfig tracker =
          ConfigFile.TrackerConfig.defaults()
              .withProjects(java.util.Arrays.asList("ABC", " ", null, " XYZ "));

      assertThat(tracker.projectsOrAll()).containsExactly("ABC", "XYZ");
    }

    @Test
    void readsTheIntakeCapBesideTrackerProjects() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  "{\"tracker\":{\"projects\":[\"ABC\"],\"intake\":{\"maxYours\":3}}}",
                  ConfigFile.class);

      assertThat(config.tracker().projectsOrAll()).containsExactly("ABC");
      assertThat(config.tracker().maxYours()).isEqualTo(3);
    }

    @Test
    void readsTheTakeScreenBesideTheIntakeCap() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  """
                  {"tracker":{"screen":{"refusePatterns":["iban"],\
                  "allowedAttachmentTypes":["png"]}}}\
                  """,
                  ConfigFile.class);

      TicketScreen screen = config.tracker().screenOrEmpty();

      assertThat(screen.refusePatterns()).containsExactly("iban");
      assertThat(screen.allowedTypes()).containsExactly("png");
    }

    @Test
    void readsTheScreenAsEmptyWhereOnlyOneOfItsTwoListsIsSet() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  "{\"tracker\":{\"screen\":{\"refusePatterns\":[\"iban\"]}}}", ConfigFile.class);

      assertThat(config.tracker().screenOrEmpty().allowedTypes()).isEmpty();
    }

    @Test
    void screensNothingWhereTheTrackerHasNoScreen() {
      assertThat(ConfigFile.TrackerConfig.defaults().screenOrEmpty().isEmpty()).isTrue();
    }

    @Test
    void capsIntakeOnNothingWhereMaxYoursIsUnset() {
      assertThat(ConfigFile.TrackerConfig.defaults().maxYours()).isNull();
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
      assertThat(ConfigFile.LoopBreakerConfig.defaults().withPerHour(configured).perHourOrDefault())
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
      assertThat(ConfigFile.LoopBreakerConfig.defaults().withRounds(configured).roundsOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,3", "1,1", "19,19"},
        nullValues = "null")
    void resolvesHowManyRoundsRunningMayResolveNoThreadBeforeTheTaskStops(
        Integer configured, int expected) {
      assertThat(
              ConfigFile.LoopBreakerConfig.defaults()
                  .withStalledRounds(configured)
                  .stalledRoundsOrDefault())
          .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,4", "1,1", "9,9"},
        nullValues = "null")
    void resolvesHowManyShipsMayGoRoundBeforeTheTaskStops(Integer configured, int expected) {
      assertThat(ConfigFile.LoopBreakerConfig.defaults().withShips(configured).shipsOrDefault())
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
                  .withSessions(
                      new ConfigFile.Sessions(null, null, null, null, null, configured, null))
                  .maxTasksOrDefault())
          .isEqualTo(expected);
    }
  }

  @Nested
  class ReplyPosting {
    @Test
    void postsEveryDraftedReplyUnlessTheHumanSwitchedPostingOffOrFilteredByAuthor() {
      assertThat(ConfigFile.CodeReviewConfig.defaults().shipPostsEveryDraft()).isTrue();
      assertThat(
              ConfigFile.CodeReviewConfig.defaults()
                  .withPostReviewReplies(false)
                  .shipPostsEveryDraft())
          .isFalse();
      assertThat(
              ConfigFile.CodeReviewConfig.defaults()
                  .withReplyAuthors(List.of("alice"))
                  .shipPostsEveryDraft())
          .isFalse();
    }

    @Test
    void repliesToPeopleWaitForTheHumanUnlessWhereTheHumanSwitchedItOn() {
      assertThat(ConfigFile.CodeReviewConfig.defaults().repliesToPeopleUnaskedOrDefault())
          .isFalse();
      assertThat(
              new ConfigFile.CodeReviewConfig(null, null, null, true, null)
                  .repliesToPeopleUnaskedOrDefault())
          .isTrue();
    }

    @Test
    void repliesToEveryThreadAuthorWhereNoFilterIsWritten() {
      assertThat(ConfigFile.CodeReviewConfig.defaults().reviewReplyAuthorsOrEmpty()).isEmpty();
      assertThat(
              ConfigFile.CodeReviewConfig.defaults()
                  .withReplyAuthors(List.of("alice"))
                  .reviewReplyAuthorsOrEmpty())
          .containsExactly("alice");
    }

    @Test
    void sharedReviewBotsAreEmptyWhereNoneIsWrittenAndTheWrittenOnesElse() {
      assertThat(ConfigFile.CodeReviewConfig.defaults().reviewBotsOrEmpty()).isEmpty();
      assertThat(
              new ConfigFile.CodeReviewConfig(null, null, null, null, List.of("scanner"))
                  .reviewBotsOrEmpty())
          .containsExactly("scanner");
    }
  }

  @Nested
  class JudgingAndVisualize {
    @Test
    void judgesByTheBriefTheHumanNamedAndOtherwiseByTheShippedOne() {
      assertThat(ArbiterConfig.defaults().withBrief("my-brief.md").briefOrDefault())
          .isEqualTo("my-brief.md");
      assertThat(ArbiterConfig.defaults().withBrief(" ").briefOrDefault())
          .isEqualTo("roles/master/brief.md");
    }

    @Test
    void visualizeIsOffUnlessTheHumanTurnedItOn() {
      assertThat(AgentConfig.defaults().visualizeOrDefault().enabledOrDefault()).isFalse();
      assertThat(new VisualizeConfig(true, null).enabledOrDefault()).isTrue();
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
