package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class MasterPromptsTest {

  private final QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");
  private final PanelBriefs briefsPair = new PanelBriefs("judge hard", "never commit unasked");
  private final TaskState reviewPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING).build();
  private final TaskState planPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING).build();
  private final TaskState inProgress =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

  private static final List<PanelRole> TWO =
      List.of(
          new PanelRole("chaplain", "should it exist", "", List.of(), ""),
          new PanelRole("developer", "is the code right", "", List.of(), ""));

  @Nested
  class ReviewerBriefing {
    @Test
    void showsEachReviewerTheBriefTheAuthorWorkedTo() {
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", false, new TicketReach(true, ""));

      assertThat(shared).contains("never commit unasked");
    }

    @Test
    void tellsEachReviewerTheFlagsItsGitReadsMustCarry() {
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", false, new TicketReach(true, ""));

      assertThat(shared).contains("`--no-ext-diff --no-textconv`");
    }

    @Test
    void tellsEachReviewerHowToReadWorktreePastTheFirst() {
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", false, new TicketReach(true, ""));

      assertThat(shared).contains("`git -C <worktree>`");
    }

    @Test
    void tellsEachReviewerToReadEveryListedWorktreeByAbsolutePathWithoutShellDetours() {
      TaskState twoRepos =
          TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      TaskRepo.of("proj", "/wt/ABC-1-proj"), TaskRepo.of("lib", "/wt/ABC-1-lib")))
              .build();

      String prompt = MasterPrompts.quote("ABC-1", twoRepos, emptyRead);
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", false, new TicketReach(true, ""));

      assertThat(prompt).contains("/wt/ABC-1-proj", "/wt/ABC-1-lib");
      assertThat(shared)
          .contains("no `cd`, cat, ls or find")
          .contains("Read, Grep and Glob take absolute paths into each worktree listed");
    }

    @Test
    void letsReviewerStandingInForTheHumanDecideWhatItWouldHaveAsked() {
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", true, new TicketReach(true, ""));

      assertThat(shared).contains("never answer question");
    }
  }

  @Nested
  class ReviewerRoundFacts {
    @Test
    void quotesTheRequestNamingSpecBeforeTheTicketToEachReviewer() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1",
              reviewPending,
              new QuotedRound(
                  "The spec at docs/v3.md is source of truth",
                  "Summary: accept v3 calls",
                  "",
                  "",
                  List.of(),
                  ""));

      assertThat(prompt)
          .containsSubsequence(
              "<outside source=\"request\">\nThe spec at docs/v3.md is source of truth\n</outside>",
              "<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>");
    }

    @Test
    void showsThePlanReviewerTheRequestNamingSpecBeforeTheTicket() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              new QuotedRound(
                  "The spec at docs/v3.md is source of truth",
                  "Summary: accept v3 calls",
                  "",
                  "",
                  List.of(),
                  ""),
              false,
              new TicketReach(true, ""));

      assertThat(prompt)
          .containsSubsequence(
              "<outside source=\"request\">\nThe spec at docs/v3.md is source of truth\n</outside>",
              "<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>",
              "A document the request names as source of truth is the yardstick");
    }

    @Test
    void quotesTheTicketReadForTheRoundToEachReviewer() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1",
              reviewPending,
              new QuotedRound("", "Summary: accept v3 calls", "", "", List.of(), ""));

      assertThat(prompt)
          .contains("<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>");
    }

    @Test
    void quotesTheProbesJagtRanToEachReviewerAsFacts() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING)
              .gate(gb ->
                  gb.probes(
                      List.of(
                          Probe.specified(Probe.Kind.COMMAND, List.of("./gradlew", "test"), 0)
                              .probed(true, "exit 0"))))
              .build();

      String prompt = MasterPrompts.quote("ABC-1", task, emptyRead);

      assertThat(prompt).contains("<probes>\ncommand ./gradlew test — passed\nexit 0\n</probes>");
    }

    @Test
    void quotesTheDiffReadForTheRoundToEachReviewer() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1", reviewPending, new QuotedRound("", "", "+int x;\n", "", List.of(), ""));

      assertThat(prompt).contains("<diff>\n+int x;\n</diff>");
    }

    @Test
    void quotesTheDiffAfterEveryTextTheRolesShare() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1",
              reviewPending,
              new QuotedRound(
                  "the request",
                  "Summary: accept v3 calls",
                  "+int x;\n",
                  "- keep the extraction per the human",
                  List.of("rename it everywhere"),
                  "disputed: drop v2"));

      assertThat(prompt)
          .containsSubsequence(
              "Summary: accept v3 calls",
              "disputed: drop v2",
              "- keep the extraction per the human",
              "rename it everywhere",
              "<diff>\n+int x;\n</diff>");
    }

    @Test
    void namesTheRoundsTicketToEachReviewerWhereTheTaskHasOne() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
              .build();

      String prompt = MasterPrompts.quote("ABC-1", task, emptyRead);

      assertThat(prompt)
          .contains("ticket https://tracker.example/ABC-1.")
          .doesNotContain("ticket none");
    }
  }

  @Nested
  class PlanReaderBriefing {
    @Test
    void showsThePlanReaderTheProbesJagtWillRun() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING)
              .gate(gb ->
                  gb.probes(List.of(Probe.specified(Probe.Kind.REF, List.of("refs/tags/v1"), 0))))
              .build();

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              task,
              "judge hard",
              "1. tag v1",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt).contains("<probes>\nref refs/tags/v1\n</probes>");
    }

    @Test
    void judgesThePlanAgainstTheTicketItQuotes() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              new QuotedRound("", "Summary: accept v3 calls", "", "", List.of(), ""),
              false,
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>",
              "<plan>\n1. add the v3 route\n</plan>",
              "whether this plan does what the request and the ticket ask")
          .doesNotContain("<session_notes>", "wrote no plan.md", "never answer question");
    }

    @Test
    void tellsPlanReaderLoadingNoServerThatTheTicketWasNeverRead() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              emptyRead,
              false,
              new TicketReach(false, ""));

      assertThat(prompt).doesNotContain("tracker tools").contains("The ticket was not read");
    }

    @Test
    void sendsPlanReaderLoadingServerToItsMcpToolsWhicheverServerThatIs() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains("Read the ticket with your MCP tools")
          .doesNotContain("tracker tools");
    }

    @Test
    void sendsPlanReaderToTheUnreadTicketWhenTheRequestIsQuoted() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              new QuotedRound("Add the v3 route", "", "", "", List.of(), ""),
              false,
              new TicketReach(true, ""));

      assertThat(prompt).contains("Read the ticket with your MCP tools");
    }

    @Test
    void tellsPlanReaderHowToWriteItsGitReads() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt).contains("`--no-ext-diff --no-textconv`", "`git -C <worktree>`");
    }

    @Test
    void holdsPlanReaderToTheFactThatTheSessionWroteNoPlan() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1", planPending, "judge hard", "", emptyRead, false, new TicketReach(true, ""));

      assertThat(prompt)
          .contains("The session wrote no plan.md: that alone is not ready.")
          .doesNotContain("<plan>");
    }

    @Test
    void letsPlanReaderStandingInForTheHumanDecideWhatTheTicketLeavesOpen() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              emptyRead,
              true,
              new TicketReach(true, ""));

      assertThat(prompt).contains("never answer question");
    }
  }

  @Nested
  class MasterQuestionReads {
    @Test
    void tellsTheMasterAnsweringQuestionHowToWriteItsGitReads() {

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, ""));

      assertThat(prompt).contains("`--no-ext-diff --no-textconv`", "`git -C <worktree>`");
    }

    @Test
    void returnsFactQuestionNamingNoSearchedSourceWithFindIt() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "which customer is it?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, ""));

      assertThat(prompt).contains("naming no source it searched", "`find it`");
    }

    @Test
    void tellsTheMasterAnsweringQuestionToReadOnlyWorktreesAndNotToStayUndecidedOnRefusedRead() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "The task's worktrees are the only code you read.",
              "A refused read is never by itself a ground to leave the answer undecided",
              "name what you could not read");
    }

    @Test
    void tellsTheMasterWhichMovesItsCasesAllowWhereItsLastPressWasRefused() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "keep v2?",
                  "",
                  List.of(),
                  List.of(),
                  false,
                  Optional.of(List.of("deploy", "ship"))),
              new TicketReach(true, ""));

      assertThat(prompt).contains("no case allows at this status", "allow here: deploy, ship.");
    }

    @Test
    void tellsTheMasterNoMoveIsAllowedWhereItsCasesAllowNone() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.of(List.of())),
              new TicketReach(true, ""));

      assertThat(prompt).contains("allow here: none.");
    }

    @Test
    void tellsTheMasterAnsweringQuestionWithNoServerThatTheTicketWasNeverRead() {

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt).contains("The ticket was not read").doesNotContain("Read the ticket");
    }

    @Test
    void quotesWhatJagtReadFromTheTrackerAsTheAnswerToTheMaster() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "Is ABC-7 closed?",
                  "",
                  List.of(),
                  List.of("ABC-7: status \"Done\", at the stage that closes work: yes"),
                  false,
                  Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt)
          .contains(
              "<tracker_facts>\nABC-7: status \"Done\", at the stage that closes work: yes\n"
                  + "</tracker_facts>");
    }

    @Test
    void quotesNoTrackerFactsWhereTheQuestionNamesNoTicket() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt).doesNotContain("tracker_facts");
    }

    @Test
    void namesTheTaskItsWorktreesAndItsTicketToTheMasterAnsweringQuestion() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
              .build();

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              task,
              briefsPair,
              new PanelAsked(
                  "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "The task: ABC-1, worktrees [/wt/ABC-1-proj]",
              "ticket https://tracker.example/ABC-1.");
    }

    @Test
    void namesWhereTheSessionsNotesAndContextLieInEachWorktreeToTheMasterAnsweringQuestion() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              task,
              briefsPair,
              new PanelAsked(
                  "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, ""));

      assertThat(prompt).contains("[/wt/ABC-1-proj/task_notes.md, /wt/ABC-1-proj/task_context.md]");
    }
  }

  @Nested
  class MasterDecisionRules {
    @Test
    void asksTheMasterToPickTheRouteNeedingNoExtraRightsWhereTheTicketNamesTwo() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "route A or route B?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt).contains("which of the ticket's own routes", "no right the session lacks");
    }

    @Test
    void asksTheMasterToDecideTheSessionsQuestionRatherThanDeferIt() {

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt).contains("outcome=question — keep v2?").contains("Never answer question");
    }

    @Test
    void asksTheMasterForTheChangeThatTurnsRedCheckGreenRatherThanAnOverride() {

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              reviewPending,
              briefsPair,
              new PanelAsked(
                  "outcome=question — refactor, or override the gate?",
                  "",
                  List.of(),
                  List.of(),
                  false,
                  Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt)
          .contains(
              "an override, an exception or a human's action is no answer while a change in"
                  + " the worktrees can pass it");
    }

    @Test
    void asksTheMasterToTakeTheBestOptionOnceItsAnswersChangedNothing() {

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              reviewPending,
              briefsPair,
              new PanelAsked(
                  "outcome=question — override the gate?",
                  "",
                  List.of(),
                  List.of(),
                  true,
                  Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt).contains("where options remain, recommend the best and take it");
    }

    @Test
    void opensEveryMasterReadOnTheTaskFinishedGreenRatherThanOnJudging() {

      String answer =
          MasterPrompts.answerPrompt(
              "ABC-1",
              reviewPending,
              briefsPair,
              new PanelAsked(
                  "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(false, ""));
      String review =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", true, new TicketReach(true, ""));

      assertThat(answer)
          .startsWith(
              "<goal>\nYour goal is the task finished: ready to merge, its request's checks green");
      assertThat(review)
          .startsWith(
              "<goal>\nYour goal is the task finished: ready to merge, its request's checks green");
    }
  }

  @Nested
  class PromptRulesAndRoles {
    @Test
    void definesAllFiveSeveritiesToThePlanReaderAsToEveryRoundReader() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "- blocking: someone relying on it today breaks.",
              "- wrong: not what the ticket asks.",
              "- unguarded: right, but nothing fails when it breaks.",
              "- unproven: you would decide it",
              "- noise: style or taste.")
          .doesNotContain("Only noise lets the plan pass");
    }

    @Test
    void rulesWordingGlossaryAndStyleNeverStopTheRound() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "only for correctness or a stated requirement",
              "wording, glossary and style are noise");
    }

    @Test
    void tagsTheRoleAndForbidsPreambleInEveryMasterPrompt() {
      QuotedRound read = emptyRead;

      assertThat(MasterPrompts.prompt(TWO.getFirst()))
          .startsWith("<role>You are the chaplain")
          .endsWith("</role>\nRespond directly, no preamble.");
      assertThat(
              MasterPrompts.planPrompt(
                  "ABC-1", planPending, "judge hard", "", read, false, new TicketReach(true, "")))
          .contains("<role>You judge the plan of task ABC-1")
          .endsWith("Respond directly, no preamble.");
      assertThat(
              MasterPrompts.answerPrompt(
                  "ABC-1",
                  planPending,
                  new PanelBriefs("judge hard", "author"),
                  new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
                  new TicketReach(true, "")))
          .contains("<role>You stand in for the human on task ABC-1.</role>")
          .endsWith("Respond directly, no preamble.");
    }

    @Test
    void holdsEveryReviewerToWhatEarlierRoundsSettled() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1",
              reviewPending,
              new QuotedRound("", "", "", "- keep the extraction per the human", List.of(), ""));

      assertThat(prompt).contains("binding").contains("- keep the extraction per the human");
    }
  }

  @Nested
  class HumanAndSessionFacts {
    @Test
    void quotesWhatTheHumanTypedToTheSessionToEachReviewer() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1",
              reviewPending,
              new QuotedRound(
                  "", "", "", "- keep the old field name", List.of("rename it everywhere"), ""));

      assertThat(prompt).contains("<human_said>\nrename it everywhere\n</human_said>");
    }

    @Test
    void quotesTheSessionsNotesSoReviewerCanCheckWhatItDisputed() {

      String prompt =
          MasterPrompts.quote(
              "ABC-1",
              reviewPending,
              new QuotedRound(
                  "", "", "", "", List.of(), "disputed: drop v2 — Api.kt:12 has no caller"));

      assertThat(prompt)
          .contains(
              "<session_notes>\ndisputed: drop v2 — Api.kt:12 has no caller\n</session_notes>");
    }

    @Test
    void quotesWhatTheHumanTypedToTheSessionWhenAnsweringInTheirStead() {

      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked(
                  "outcome=question — rename the field?",
                  "",
                  List.of("rename it everywhere"),
                  List.of(),
                  false,
                  Optional.empty()),
              new TicketReach(false, ""));

      assertThat(prompt).contains("<human_said>\nrename it everywhere\n</human_said>");
    }

    @Test
    void quotesTheSessionsNotesToThePlanReader() {

      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. add the v3 route",
              new QuotedRound("", "", "", "", List.of(), "disputed: the ticket row 2"),
              false,
              new TicketReach(true, ""));

      assertThat(prompt).contains("<session_notes>\ndisputed: the ticket row 2\n</session_notes>");
    }

    @Test
    void quotesTheFirstTwentyWorktreesWithTheTotalOfTheRest() {
      TaskState epic =
          TaskStateBuilder.of("proj", "/wt/r0", TaskStatus.REVIEW_PENDING)
              .repos(
                  IntStream.range(0, 22).mapToObj(i -> TaskRepo.of("r" + i, "/wt/r" + i)).toList())
              .build();

      String prompt = MasterPrompts.quote("ABC-1", epic, emptyRead);

      assertThat(prompt).contains("/wt/r19, ", "… 2 more of 22").doesNotContain("/wt/r20");
    }

    @Test
    void quotesTheLastWorktreeOfTwentyWithoutFoldedCount() {
      TaskState epic =
          TaskStateBuilder.of("proj", "/wt/r0", TaskStatus.REVIEW_PENDING)
              .repos(
                  IntStream.range(0, 20).mapToObj(i -> TaskRepo.of("r" + i, "/wt/r" + i)).toList())
              .build();

      String prompt = MasterPrompts.quote("ABC-1", epic, emptyRead);

      assertThat(prompt).contains("/wt/r19]").doesNotContain("more of");
    }
  }

  @Nested
  class RefusedReads {
    @Test
    void countsNoFencedOrReplacedReadAsFailureWhenReviewing() {
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", false, new TicketReach(true, ""));

      assertThat(shared)
          .contains(
              "review_replies.md is fenced",
              "or one another read replaced, is never a failure: decide on the code and the"
                  + " question");
    }

    @Test
    void countsNoFencedOrReplacedReadAsFailureWhenJudgingPlan() {
      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. tag v1",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "review_replies.md is fenced",
              "or one another read replaced, is never a failure: decide on the code and the"
                  + " question");
    }

    @Test
    void decidesFromTheCodeAndTheQuestionWhenReviewRepliesIsFencedAnsweringQuestion() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, ""));

      assertThat(prompt)
          .contains(
              "review_replies.md is fenced", "never a failure: decide on the code and the question")
          .doesNotContain("blank unless something stopped you reading");
    }
  }

  @Nested
  class CriteriaField {
    @Test
    void namesTheFieldHoldingTheCriteriaToTheMasterReadingTheTicketItself() {
      String prompt =
          MasterPrompts.answerPrompt(
              "ABC-1",
              inProgress,
              briefsPair,
              new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
              new TicketReach(true, "Acceptance Criteria"));

      assertThat(prompt)
          .contains("Its acceptance criteria sit in the tracker field \"Acceptance Criteria\".");
    }

    @Test
    void namesNoFieldWhereNoneIsConfigured() {
      String prompt =
          MasterPrompts.planPrompt(
              "ABC-1",
              planPending,
              "judge hard",
              "1. tag v1",
              emptyRead,
              false,
              new TicketReach(true, ""));

      assertThat(prompt).doesNotContain("tracker field");
    }

    @Test
    void namesNoFieldWhereNoServerLoadsAndTheTicketWasNotRead() {
      String shared =
          MasterPrompts.shared(
              "judge hard", "never commit unasked", false, new TicketReach(false, "Criteria"));

      assertThat(shared).contains("The ticket was not read").doesNotContain("tracker field");
    }
  }
}
