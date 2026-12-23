package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestAlphaAndBetaTaskBuilder.alphaAndBetaTask;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardVerdictsTest extends BoardPageContext {

  @Autowired
  BoardCardVerdictsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class ReviewVerdictMarks {
    @Test
    void cardShowsTheTaskAsTheProjectionDescribesIt() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.APPROVED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .alias")).hasText("a1");
      assertThat(getPage().locator("article .id")).hasText("ABC-1");
      assertThat(getPage().locator("article .badge")).hasText("you can deploy it");
      assertThat(getPage().locator("article .title")).hasText("Widget layout is off");
      assertThat(getPage().locator("article .detail")).hasCount(0);
    }

    @Test
    void flaggedCardStaysFlaggedAfterTheBoardIsReloaded() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .build());
      openLiveBoard();

      getPage().locator("article button.flag").click();
      getPage().reload();

      assertThat(getPage().locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      assertThat(getPage().locator("article button.flag")).hasAttribute("aria-pressed", "true");
    }

    @Test
    void cardColoursItsLineByTheKindTheServerNamesNotByItsWords() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_FAILED)
                  .standing(sb -> sb.message("lint red"))
                  .build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.DEPLOY_CONFLICT).build());

      openLiveBoard();

      assertThat(getPage().locator("article .detail.problem")).hasText("PROBLEM: lint red");
      getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(getPage().locator("article .detail.you")).containsText("NEEDS YOU");
    }

    @Test
    void doesNotShoutAboutQuestionWhilePollIsStillReadingTheRoundItWasAskedOn() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .standing(sb -> sb.message("which lock do we take").report(AgentReport.QUESTION))
                  .round(rb ->
                      rb.mrCreatedAt(getBreakable().nowMillis())
                          .lastPolledAt(getBreakable().nowMillis()))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .detail.problem")).hasCount(0);
      assertThat(getPage().locator("#waiting")).isHidden();
    }

    @Test
    void cardShowsTheChecksAsRedAndCarriesWhatTheHostSaidAboutThem() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("failed").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .meta .checks.red")).hasCount(1);
      assertThat(getPage().locator("article .meta .checks.red"))
          .hasAttribute("data-tip", Pattern.compile("checks: failed"));
    }

    @Test
    void markWithoutWordsIsNamedToScreenReaderAndReachableByKeyboard() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("failed").build()));

      openLiveBoard();
      Locator checks =
          getPage().getByRole(AriaRole.IMG, new Page.GetByRoleOptions().setName("checks: failed"));
      checks.focus();

      assertThat(checks).isFocused();
      assertThat(getPage().locator("#tip")).hasText("checks: failed");
    }

    @Test
    void cardIsNamedToScreenReaderByBothTheNamesItAnswersTo() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(
              getPage()
                  .getByRole(AriaRole.ARTICLE, new Page.GetByRoleOptions().setName("a1 · ABC-1")))
          .hasCount(1);
    }
  }

  @Nested
  class RequestVerdictDots {
    @Test
    void runStillGoingPulsesBesideTheRequestInsteadOfColouringIt() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb -> rb.mrCreatedAt(getBreakable().nowMillis()))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("running").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .meta .checks.running")).hasCount(1);
      assertThat(getPage().locator("article .meta a.mr-age")).hasClass("mr-age");
    }

    @Test
    void theRequestWearsTickOnceSomebodyHasApprovedIt() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb -> rb.approved(false))
                  .build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.REVIEWED)
                  .repos(List.of(alphaRepo("ABC-2").withMrUrl("https://host.example/mr/8")))
                  .round(rb -> rb.approved(true))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .meta a.mr-age")).hasText("request");
      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("not approved yet"));
      getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(getPage().locator("article .meta a.mr-age.approved")).hasText("request ✓");
    }

    @Test
    void redRunDoesNotSwallowTheApprovalItLandedOn() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb -> rb.approved(true))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("failed").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .meta a.mr-age.approved")).hasText("request ✓");
      assertThat(getPage().locator("article .meta .checks.red")).hasCount(1);
    }

    @Test
    void checksThatPassedWearTheirOwnDotAndLeaveTheRequestPlain() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb -> rb.mrCreatedAt(getBreakable().nowMillis()).approved(false))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .meta .checks.green"))
          .hasAttribute("data-tip", Pattern.compile("checks: success"));
      assertThat(getPage().locator("article .meta a.mr-age")).hasClass("mr-age");
    }

    @Test
    void verdictNothingCanReadWearsNoDotAndKeepsTheHostsWordOnTheRequest() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("completed").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .meta .checks")).hasCount(0);
      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("checks: completed"));
    }

    @Test
    void requestNoReadHasSeenYetWearsNoVerdictAndSaysSoOnHover() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .meta .checks")).hasCount(0);
      assertThat(getPage().locator("article .meta a.mr-age")).hasText("request");
      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("checks: nothing has read them yet"));
    }

    @Test
    void taskSpanningRepositoriesWearsOneTickForAllOfThem() {
      getState()
          .putTask(
              "ABC-1",
              alphaAndBetaTask(BoardRootModel.ROOT)
                  .withLastActiveAt(getBreakable().nowMillis())
                  .build()
                  .round(rb -> rb.approved(true))
                  .build()
                  .withChecks(c -> c.withChecksRead("failed", null)));

      openLiveBoard();

      assertThat(getPage().locator("article .meta a.mr-age")).hasCount(2);
      assertThat(getPage().locator("article .meta .tick")).hasCount(1);
      assertThat(getPage().locator("article .meta .checks.red")).hasCount(1);
    }
  }
}
