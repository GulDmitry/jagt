package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class AgentStatusMessageTest {

  private final MessageContext context =
      new MessageContext(List.of("api"), false, List.of("api", "registry"));

  static Stream<Arguments> uncheckedLists() {
    return Stream.of(
        arguments(
            new Blocked(null, List.of(" lint ", "", "lint", "sonar")), List.of("lint", "sonar")),
        arguments(new Blocked(null, List.of()), List.of()),
        arguments(Blocked.none(), null));
  }

  @Nested
  class OutcomeAndStatusRules {
    @Test
    void namesEveryOutcomeWordTheReportKindsSpell() {
      assertThat(AgentStatusMessage.OUTCOMES)
          .containsExactlyInAnyOrder(
              "progress",
              "question",
              "permission",
              "no_changes",
              "no_plan",
              "wait",
              "reproduced",
              "not_reproducible");
    }

    @Test
    void refusesAnOutcomeItDoesNotNameInsteadOfReadingTheMessageInstead() {
      var said = AgentStatusMessage.of("IN_PROGRESS", "still going").withOutcome("done");

      assertThat(said.reportViolations(MessageContext.NONE))
          .extracting(Violation::field)
          .containsExactly("outcome");
    }

    @Test
    void refusesStatusThisMachineDoesNotHave() {
      var said = AgentStatusMessage.of("ALMOST_DONE", "still going");

      assertThat(said.reportViolations(MessageContext.NONE))
          .extracting(Violation::field)
          .containsExactly("status");
    }

    @Test
    void refusesStatusOnlyJagtSetsNamingOnlyTheReportableOnes() {
      var said = AgentStatusMessage.of("DEPLOYED", "landed");

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation ->
              assertThat(violation.expected())
                  .isEqualTo(
                      "one of [PLAN_PENDING, IN_PROGRESS, REVIEW_PENDING, SHIPPING, CI_POLLING,"
                          + " CI_FAILED]"));
    }

    @Test
    void namesEveryBrokenRuleAtOnceSoSenderFixesThemInOneGo() {
      var said =
          new AgentStatusMessage("ALMOST_DONE", "shipped", "done", "git@host:proj.git", Map.of());

      assertThat(said.reportViolations(MessageContext.NONE)).hasSize(3);
    }

    @Test
    void readsAnOutcomeTypedIntoTheMessageAsWordsWhenNoOutcomeFieldWasSent() {
      var said = AgentStatusMessage.of("REVIEW_PENDING", "outcome=question: which branch?");

      Reported accepted = said.accepted(MessageContext.NONE).orElseThrow();
      assertThat(accepted.claimed()).isEqualTo(AgentReport.PLAIN);
      assertThat(accepted.detail()).isEqualTo("outcome=question: which branch?");
    }

    @Test
    void takesWhatTheOutcomeFieldClaimsOverWhatTheMessageOpensWith() {
      var question =
          AgentStatusMessage.of("REVIEW_PENDING", "which one?").withOutcome(" Question ");
      var none = AgentStatusMessage.of("REVIEW_PENDING", "all handled").withOutcome("no-changes");
      var progress =
          AgentStatusMessage.of("REVIEW_PENDING", "outcome=question: x").withOutcome("progress");

      assertThat(question.accepted(MessageContext.NONE).orElseThrow().claimed())
          .isEqualTo(AgentReport.QUESTION);
      assertThat(none.accepted(MessageContext.NONE).orElseThrow().claimed())
          .isEqualTo(AgentReport.NO_CHANGES);
      assertThat(progress.accepted(MessageContext.NONE).orElseThrow().claimed())
          .isEqualTo(AgentReport.PLAIN);
    }

    @Test
    void acceptsNothingThatBrokeRule() {
      assertThat(AgentStatusMessage.of("ALMOST_DONE", "x").accepted(MessageContext.NONE)).isEmpty();
    }
  }

  @Nested
  class RequestLinkForms {
    @Test
    void refusesRoundThatIsOutForReviewWithNoRequestAnywhereInIt() {
      var said = AgentStatusMessage.of("CI_POLLING", "shipped it");

      assertThat(said.reportViolations(MessageContext.NONE))
          .extracting(Violation::expected)
          .allSatisfy(expected -> assertThat(expected).contains("required with CI_POLLING"));
    }

    @Test
    @Tag("scenario:protocol/ci-polling-without-a-request-a-question-without-a-message")
    void acceptsRoundWithNoRequestWhereJagtOpensIt() {
      var said = AgentStatusMessage.of("CI_POLLING", "committed");

      assertThat(said.reportViolations(MessageContext.NONE.withJagtOpensRequest(true))).isEmpty();
    }

    @Test
    void acceptsRoundWhoseRequestWasWrittenIntoTheMessage() {
      var said = AgentStatusMessage.of("CI_POLLING", "review request: https://host/mr/9");

      assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
    }

    @Test
    void refusesBothLinkFormsAtOnceBecauseNeitherWinsWithoutGuessing() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(
                      "https://host/mr/9", Map.of("api", "https://host/api/mr/1")));

      assertThat(
              said.reportViolations(new MessageContext(List.of("api"), false, java.util.List.of())))
          .extracting(Violation::field)
          .containsExactly("reviewRequests");
    }

    @Test
    void refusesLinkNobodyCanOpen() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(new AgentStatusMessage.Request("git@host:proj.git", Map.of()));

      assertThat(said.reportViolations(MessageContext.NONE))
          .extracting(Violation::field)
          .contains("reviewRequestUrl");
    }

    @Test
    void readsTheSessionsOwnRepositoryAsTheLinkHumanFollowsFirst() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(
                      null,
                      Map.of("api", "https://host/api/mr/1", "web", "https://host/web/mr/2")));

      assertThat(
              said.accepted(new MessageContext(List.of("web", "api"), false, java.util.List.of()))
                  .orElseThrow()
                  .link())
          .isEqualTo("https://host/web/mr/2");
    }

    @Test
    void readsTheLinkFromTheFieldTheMapAndTheMessageInThatOrder() {
      var field =
          AgentStatusMessage.of("CI_POLLING", "see https://host/other")
              .withRequest(new AgentStatusMessage.Request("  https://host/mr/1 ", Map.of()));
      var message = AgentStatusMessage.of("CI_POLLING", "request https://host/mr/2 opened");
      var neither = AgentStatusMessage.of("REVIEW_PENDING", "all handled");

      assertThat(field.accepted(MessageContext.NONE).orElseThrow().link())
          .isEqualTo("https://host/mr/1");
      assertThat(message.accepted(MessageContext.NONE).orElseThrow().link())
          .isEqualTo("https://host/mr/2");
      assertThat(neither.accepted(MessageContext.NONE).orElseThrow().link()).isNull();
    }

    @Test
    void keepsEveryRequestTheReportNamedForTheRoundToRecord() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(
                      null,
                      Map.of("api", "https://host/api/mr/1", "web", "https://host/web/mr/2")));

      assertThat(
              said.accepted(new MessageContext(List.of("api", "web"), false, java.util.List.of()))
                  .orElseThrow()
                  .requests())
          .containsOnlyKeys("api", "web");
    }
  }

  @Nested
  class RequestRepositoryChoice {
    @Test
    void refusesRequestFiledUnderProjectTheTaskDoesNotHave() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(null, Map.of("nope", "https://host/mr/9")));

      assertThat(
              said.reportViolations(
                  new MessageContext(List.of("api", "web"), false, java.util.List.of())))
          .extracting(Violation::expected)
          .allSatisfy(expected -> assertThat(expected).contains("not on this task"));
    }

    @Test
    void refusesEveryRequestUnderProjectTheTaskDoesNotHaveByNamingIt() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(null, Map.of("nope", "https://host/mr/9")));

      assertThat(
              said.reportViolations(
                  new MessageContext(List.of("api", "web"), false, java.util.List.of())))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("reviewRequests"))
          .satisfies(violation ->
              assertThat(violation.expected())
                  .isEqualTo("project 'nope' is not on this task; its projects are [api, web]"));
    }

    @Test
    void acceptsRequestFiledUnderProjectOfTheTask() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(null, Map.of("web", "https://host/mr/9")));

      assertThat(
              said.reportViolations(
                  new MessageContext(List.of("api", "web"), false, java.util.List.of())))
          .isEmpty();
    }

    @Test
    void leavesTheProjectsAloneWhenTheTaskIsNotKnown() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(null, Map.of("nope", "https://host/mr/9")));

      assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
    }

    @Test
    void readsTheOnlyRequestAsTheLinkWhenTheSessionsOwnRepositoryHasNone() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(null, Map.of("web", "https://host/web/mr/2")));

      assertThat(
              said.accepted(new MessageContext(List.of("api", "web"), false, java.util.List.of()))
                  .orElseThrow()
                  .link())
          .isEqualTo("https://host/web/mr/2");
    }

    @Test
    void readsTheOnlyRequestAsTheLinkWhenTheTaskIsNotKnown() {
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(
                  new AgentStatusMessage.Request(null, Map.of("web", "https://host/web/mr/2")));

      assertThat(said.accepted(MessageContext.NONE).orElseThrow().link())
          .isEqualTo("https://host/web/mr/2");
    }

    @Test
    void linksTheFirstRequestInTheTasksRepositoryOrderWhenNoneIsOnThePrimaryRepository() {
      Map<String, String> requests = new LinkedHashMap<>();
      requests.put("auth", "https://host/auth/mr/6");
      requests.put("queue", "https://host/queue/mr/5");
      requests.put("cache", "https://host/cache/mr/4");
      requests.put("web", "https://host/web/mr/3");
      requests.put("db", "https://host/db/mr/2");
      requests.put("api", "https://host/api/mr/1");
      var said =
          AgentStatusMessage.of("CI_POLLING", "shipped")
              .withRequest(new AgentStatusMessage.Request(null, requests));

      assertThat(
              said.accepted(
                      new MessageContext(
                          List.of("main", "api", "db", "web", "cache", "queue", "auth"),
                          false,
                          java.util.List.of()))
                  .orElseThrow()
                  .link())
          .isEqualTo("https://host/api/mr/1");
    }
  }

  @Nested
  class ReportReasonRules {
    @Test
    void refusesReportGivingNoReason() {
      var said = AgentStatusMessage.of("IN_PROGRESS", "working");

      assertThat(said.violations(MessageContext.NONE))
          .extracting(Violation::field)
          .containsExactly("why");
    }

    @Test
    void refusesReasonLongerThanOneSentenceNamingTheLimit() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "working",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "the human asked for the billing repository because the invoice export reads it, and"
                  + " the change crosses both sides of the contract",
              Map.of());

      assertThat(said.violations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation ->
              assertThat(violation).hasToString("why: at most 120 characters, not 129"));
    }

    @Test
    void acceptsReportWithItsReason() {
      var said =
          new AgentStatusMessage(
              "REVIEW_PENDING",
              "done",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "work done, tests green, ready for review",
              Map.of());

      assertThat(said.violations(MessageContext.NONE)).isEmpty();
    }

    @Test
    void refusesTheFirstReportThatLeavesOutSwitchThatIsOn() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "working",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "starting work",
              Map.of());

      assertThat(
              said.violations(
                  MessageContext.NONE.withSwitchesOn(List.of("visualize")).withFirstReport(true)))
          .extracting(Violation::field)
          .containsExactly("switches");
    }

    @Test
    void acceptsTheFirstReportWhenNoSwitchIsOwed() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "working",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "starting work",
              Map.of());

      assertThat(said.violations(MessageContext.NONE)).isEmpty();
    }
  }

  @Nested
  class HandBackPlanRules {
    @Test
    void handsBackTheStatusAndTheHumansHalfOfTheMessageSeparately() {
      var said = AgentStatusMessage.of("REVIEW_PENDING", "all handled").withOutcome("no_changes");

      Reported accepted = said.accepted(MessageContext.NONE).orElseThrow();
      assertThat(accepted.status()).isEqualTo(TaskStatus.REVIEW_PENDING);
      assertThat(accepted.detail()).isEqualTo("all handled");
    }

    @Test
    void refusesPlanHandBackThatLeavesOutSwitchThatIsOn() {
      var said =
          new AgentStatusMessage(
              "PLAN_PENDING",
              "plan ready",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "plan written for approval",
              Map.of());

      assertThat(said.violations(MessageContext.NONE.withSwitchesOn(List.of("visualize"))))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("switches"))
          .satisfies(violation -> assertThat(violation.expected()).contains("visualize"));
    }

    @Test
    void refusesPlanHandBackJudgingVisualizeYesWhileThePictureIsMissing() {
      var said =
          new AgentStatusMessage(
              "PLAN_PENDING",
              "plan ready",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "plan written for approval",
              Map.of("visualize", "yes — a new table"));

      assertThat(
              said.violations(
                  MessageContext.NONE
                      .withSwitchesOn(List.of("visualize"))
                      .withVisualProblem(() -> "write task_visual.md first")))
          .singleElement()
          .satisfies(violation -> assertThat(violation.expected()).contains("task_visual.md"));
    }

    @Test
    void acceptsPlanHandBackJudgingVisualizeYesOnceThePictureIsThere() {
      var said =
          new AgentStatusMessage(
              "PLAN_PENDING",
              "plan ready",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "plan written for approval",
              Map.of("visualize", "yes — a new table"));

      assertThat(said.violations(MessageContext.NONE.withSwitchesOn(List.of("visualize"))))
          .isEmpty();
    }

    @Test
    void acceptsPlanHandBackJudgingVisualizeNoWhileThePictureIsMissing() {
      var said =
          new AgentStatusMessage(
              "PLAN_PENDING",
              "plan ready",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "plan written for approval",
              Map.of("visualize", "no — a two-line fix"));

      assertThat(
              said.violations(
                  MessageContext.NONE
                      .withSwitchesOn(List.of("visualize"))
                      .withVisualProblem(() -> "write task_visual.md first")))
          .isEmpty();
    }

    @Test
    void owesNoSwitchOnLaterReportThatHandsBackNoPlan() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "working",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "back to work",
              Map.of());

      assertThat(said.violations(MessageContext.NONE.withSwitchesOn(List.of("visualize"))))
          .isEmpty();
    }

    @Test
    void carriesTheJudgementsOfAnAcceptedReport() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "working",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "starting work",
              Map.of("visualize", "no — config-only change"));

      assertThat(said.accepted(MessageContext.NONE).orElseThrow().switches())
          .containsExactly(Map.entry("visualize", "no — config-only change"));
    }

    @Test
    void readsTheFlatReportJsonAndWritesItBackEqual() throws Exception {
      var mapper = JsonMapper.builder().build();
      var flat =
          """
          {"status":"CI_POLLING","message":"shipped","outcome":"progress",
           "reviewRequestUrl":"https://host/mr/9","reviewRequests":{"api":"https://host/api/mr/1"},
           "reportSections":{"Risks":"none known"},
           "taskId":"ABC-9","needsProject":"web","unverified":["lint","sonar"],"why":"request opened","switches":{"visualize":"no"}}\
          """;

      var said = mapper.readValue(flat, AgentStatusMessage.class);

      assertThat(mapper.readTree(mapper.writeValueAsString(said))).isEqualTo(mapper.readTree(flat));
    }

    @ParameterizedTest
    @MethodSource("dev.jagt.orchestrator.protocol.AgentStatusMessageTest#uncheckedLists")
    void carriesTheChecksNobodyRanAndKeepsAnEmptyListApartFromNoList(
        Blocked blocked, @Nullable List<String> expected) {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "shipped",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              blocked,
              null,
              Map.of());

      assertThat(said.accepted(context).orElseThrow().blocked().unverified()).isEqualTo(expected);
    }
  }

  @Nested
  class PlanRules {
    @Test
    void acceptsNoPlanFromAnAutoplanTaskAndReportsIt() {
      var said =
          new AgentStatusMessage("IN_PROGRESS", "touches one file", "no_plan", null, Map.of());

      assertThat(
              said.reportViolations(new MessageContext(List.of("api"), false, java.util.List.of())))
          .isEmpty();
      assertThat(said.accepted(MessageContext.NONE).orElseThrow().noPlan()).isTrue();
    }

    @Test
    void refusesNoPlanForTaskOpenedInPlanMode() {
      var said =
          new AgentStatusMessage("IN_PROGRESS", "touches one file", "no_plan", null, Map.of());

      assertThat(
              said.reportViolations(new MessageContext(List.of("api"), true, java.util.List.of())))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("outcome"));
    }

    @Test
    void refusesNoPlanFromAnyStatusButInProgress() {
      var said =
          new AgentStatusMessage("REVIEW_PENDING", "touches one file", "no_plan", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("status"));
    }
  }

  @Nested
  class ProjectQuestionRules {
    @Test
    void carriesTheProjectQuestionNeedsWhenItIsConfiguredAndNotOnTheTask() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "needs the registry",
              "question",
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              new Blocked("registry", null),
              null,
              Map.of());

      assertThat(said.reportViolations(context)).isEmpty();
      assertThat(said.accepted(context).orElseThrow().blocked().needsProject())
          .isEqualTo("registry");
    }

    @Test
    void refusesProjectNoConfigurationHasNamingTheOnesThereAre() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "needs it",
              "question",
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              new Blocked("ghost", null),
              null,
              Map.of());

      assertThat(said.reportViolations(context))
          .singleElement()
          .satisfies(violation -> {
            assertThat(violation.field()).isEqualTo("needsProject");
            assertThat(violation.expected()).contains("not configured").contains("[api, registry]");
          });
    }

    @Test
    void refusesProjectTheTaskAlreadyHoldsNamingItsProjects() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "needs it",
              "question",
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              new Blocked("api", null),
              null,
              Map.of());

      assertThat(said.reportViolations(context))
          .singleElement()
          .satisfies(violation -> {
            assertThat(violation.field()).isEqualTo("needsProject");
            assertThat(violation.expected()).contains("already on this task").contains("[api]");
          });
    }

    @Test
    void refusesProjectNeededOutsideQuestion() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "working",
              "progress",
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              new Blocked("registry", null),
              null,
              Map.of());

      assertThat(said.reportViolations(context))
          .singleElement()
          .satisfies(violation ->
              assertThat(violation.expected()).isEqualTo("only with outcome=question"));
    }
  }

  @Nested
  class WaitRules {
    @Test
    void acceptsWaitFromWorkingSessionNamingWhatIsDown() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
      assertThat(said.accepted(MessageContext.NONE).orElseThrow().claimed())
          .isEqualTo(AgentReport.WAIT);
    }

    @Test
    void refusesWaitThatNamesNothing() {
      var said = new AgentStatusMessage("IN_PROGRESS", null, "wait", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("message"));
    }

    @Test
    void refusesQuestionThatAsksNothing() {
      var said = new AgentStatusMessage("REVIEW_PENDING", null, "question", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("message"));
    }

    @Test
    void refusesWaitFromAnyStatusButInProgress() {
      var said =
          new AgentStatusMessage(
              "REVIEW_PENDING", "db down: ping db.internal", "wait", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("status"));
    }

    @Test
    void refusesWaitWhereNothingWaits() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE.refusingWaits()))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("outcome"));
    }
  }

  @Nested
  class ReproductionRules {
    @ParameterizedTest
    @ValueSource(strings = {"reproduced", "not_reproducible"})
    @Tag("scenario:protocol/a-project-that-reproduces")
    void acceptsReproductionReportFromWorkingSessionWithItsSummary(String outcome) {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS", "500 on POST /offers, 3 of 3 tries", outcome, null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
      assertThat(said.accepted(MessageContext.NONE).orElseThrow().claimed())
          .isEqualTo(AgentReport.PLAIN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"reproduced", "not_reproducible"})
    @Tag("scenario:protocol/a-project-that-does-not-reproduce")
    void refusesReproductionReportThatSaysNothing(String outcome) {
      var said = new AgentStatusMessage("IN_PROGRESS", null, outcome, null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("message"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"reproduced", "not_reproducible"})
    @Tag("scenario:protocol/a-project-that-does-not-reproduce")
    void refusesReproductionReportFromAnyStatusButInProgress(String outcome) {
      var said = new AgentStatusMessage("REVIEW_PENDING", "shown", outcome, null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("status"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"reproduced", "not_reproducible"})
    @Tag("scenario:protocol/a-project-that-does-not-reproduce")
    void refusesReproductionReportWhereNoProjectReproduces(String outcome) {
      var said = new AgentStatusMessage("IN_PROGRESS", "shown", outcome, null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE.refusingReproduction()))
          .singleElement()
          .satisfies(violation -> assertThat(violation.field()).isEqualTo("outcome"));
    }

    @Test
    @Tag("scenario:protocol/a-project-that-does-not-reproduce")
    void keepsWaitAllowedWhereNoProjectReproduces() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

      assertThat(said.reportViolations(MessageContext.NONE.refusingReproduction())).isEmpty();
    }

    @Test
    @Tag("scenario:task-stops/the-bug-does-not-show")
    void tellsReportThatTheBugDidNotShowFromOneThatDid() {
      var did = new AgentStatusMessage("IN_PROGRESS", "shown", "reproduced", null, Map.of());
      var didNot =
          new AgentStatusMessage("IN_PROGRESS", "no 500", "not_reproducible", null, Map.of());

      assertThat(did.says(OutcomeWords.NOT_REPRODUCIBLE)).isFalse();
      assertThat(didNot.says(OutcomeWords.NOT_REPRODUCIBLE)).isTrue();
    }
  }

  @Nested
  class AllowedReplyRules {

    private final MessageContext allowing =
        MessageContext.NONE.withAllowed(
            Map.of(TaskStatus.IN_PROGRESS, Set.of(AgentReport.PLAIN, AgentReport.QUESTION)));

    @Test
    void refusesStatusTheOpenStepDoesNotTakeNamingWhatItTakes() {
      var said =
          new AgentStatusMessage(
              "REVIEW_PENDING",
              "fixed",
              null,
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "work done, ready for review",
              Map.of());

      assertThat(said.violations(allowing))
          .singleElement()
          .satisfies(violation ->
              assertThat(violation)
                  .hasToString(
                      "status: a reply the open step takes, not REVIEW_PENDING with outcome"
                          + " progress; it takes IN_PROGRESS with outcome progress, question"));
    }

    @Test
    void refusesKindTheOpenStepDoesNotTakeAtStatusItTakes() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "needs a grant",
              "permission",
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "the CLI denied the call",
              Map.of());

      assertThat(said.violations(allowing)).extracting(Violation::field).containsExactly("status");
    }

    @Test
    void acceptsReplyTheOpenStepTakes() {
      var said =
          new AgentStatusMessage(
              "IN_PROGRESS",
              "which table?",
              "question",
              new AgentStatusMessage.Request(null, Map.of()),
              null,
              Blocked.none(),
              "the schema names two tables",
              Map.of());

      assertThat(said.violations(allowing)).isEmpty();
    }
  }
}
