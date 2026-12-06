package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestAlphaAndBetaTaskBuilder.alphaAndBetaTask;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardVerdictsTest extends BoardPageContext {

  @Autowired
  BoardCardVerdictsTest(BreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class ReviewVerdictMarks {
    @Test
    void cardShowsTheTaskAsTheProjectionDescribesIt() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.APPROVED)
              .title("Widget layout is off")
              .mrUrl("https://host.example/mr/7")
              .pipelineStatus("success")
              .build());

      openLiveBoard();

      assertThat(page.locator("article .alias")).hasText("a1");
      assertThat(page.locator("article .id")).hasText("ABC-1");
      assertThat(page.locator("article .badge")).hasText("you can deploy it");
      assertThat(page.locator("article .title")).hasText("Widget layout is off");
      assertThat(page.locator("article .detail")).hasCount(0);
    }

    @Test
    void flaggedCardStaysFlaggedAfterTheBoardIsReloaded() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.IN_PROGRESS).title("Widget layout is off").build());
      openLiveBoard();

      page.locator("article button.flag").click();
      page.reload();

      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      assertThat(page.locator("article button.flag")).hasAttribute("aria-pressed", "true");
    }

    @Test
    void cardColoursItsLineByTheKindTheServerNamesNotByItsWords() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).message("lint red").build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.DEPLOY_CONFLICT).build());

      openLiveBoard();

      assertThat(page.locator("article .detail.problem")).hasText("PROBLEM: lint red");
      page.locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(page.locator("article .detail.you")).containsText("NEEDS YOU");
    }

    @Test
    void doesNotShoutAboutQuestionWhilePollIsStillReadingTheRoundItWasAskedOn() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
              .mrUrl("https://host.example/mr/7")
              .mrCreatedAt(System.currentTimeMillis())
              .lastPolledAt(System.currentTimeMillis())
              .message("which lock do we take")
              .report(AgentReport.QUESTION)
              .build());

      openLiveBoard();

      assertThat(page.locator("article .detail.problem")).hasCount(0);
      assertThat(page.locator("#waiting")).isHidden();
    }

    @Test
    void cardShowsTheChecksAsRedAndCarriesWhatTheHostSaidAboutThem() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .pipelineStatus("failed")
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta .checks.red")).hasCount(1);
      assertThat(page.locator("article .meta .checks.red"))
          .hasAttribute("data-tip", Pattern.compile("checks: failed"));
    }

    @Test
    void markWithoutWordsIsNamedToScreenReaderAndReachableByKeyboard() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .pipelineStatus("failed")
              .build());

      openLiveBoard();
      Locator checks =
          page.getByRole(AriaRole.IMG, new Page.GetByRoleOptions().setName("checks: failed"));
      checks.focus();

      assertThat(checks).isFocused();
      assertThat(page.locator("#tip")).hasText("checks: failed");
    }

    @Test
    void cardIsNamedToScreenReaderByBothTheNamesItAnswersTo() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(
              page.getByRole(AriaRole.ARTICLE, new Page.GetByRoleOptions().setName("a1 · ABC-1")))
          .hasCount(1);
    }
  }

  @Nested
  class RequestVerdictDots {
    @Test
    void runStillGoingPulsesBesideTheRequestInsteadOfColouringIt() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .mrCreatedAt(System.currentTimeMillis())
              .pipelineStatus("running")
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta .checks.running")).hasCount(1);
      assertThat(page.locator("article .meta a.mr-age")).hasClass("mr-age");
    }

    @Test
    void theRequestWearsTickOnceSomebodyHasApprovedIt() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .approved(false)
              .build());
      state.putTask(
          "ABC-2",
          alphaTask("ABC-2", TaskStatus.REVIEWED)
              .mrUrl("https://host.example/mr/8")
              .approved(true)
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta a.mr-age")).hasText("request");
      assertThat(page.locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("not approved yet"));
      page.locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(page.locator("article .meta a.mr-age.approved")).hasText("request ✓");
    }

    @Test
    void redRunDoesNotSwallowTheApprovalItLandedOn() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .pipelineStatus("failed")
              .approved(true)
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta a.mr-age.approved")).hasText("request ✓");
      assertThat(page.locator("article .meta .checks.red")).hasCount(1);
    }

    @Test
    void checksThatPassedWearTheirOwnDotAndLeaveTheRequestPlain() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .mrCreatedAt(System.currentTimeMillis())
              .pipelineStatus("success")
              .approved(false)
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta .checks.green"))
          .hasAttribute("data-tip", Pattern.compile("checks: success"));
      assertThat(page.locator("article .meta a.mr-age")).hasClass("mr-age");
    }

    @Test
    void verdictNothingCanReadWearsNoDotAndKeepsTheHostsWordOnTheRequest() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .pipelineStatus("completed")
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta .checks")).hasCount(0);
      assertThat(page.locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("checks: completed"));
    }

    @Test
    void requestNoReadHasSeenYetWearsNoVerdictAndSaysSoOnHover() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING).mrUrl("https://host.example/mr/7").build());

      openLiveBoard();

      assertThat(page.locator("article .meta .checks")).hasCount(0);
      assertThat(page.locator("article .meta a.mr-age")).hasText("request");
      assertThat(page.locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("checks: nothing has read them yet"));
    }

    @Test
    void taskSpanningRepositoriesWearsOneTickForAllOfThem() {
      state.putTask(
          "ABC-1",
          alphaAndBetaTask(root)
              .withLastActiveAt(System.currentTimeMillis())
              .build()
              .pipelineStatus("failed")
              .approved(true)
              .build());

      openLiveBoard();

      assertThat(page.locator("article .meta a.mr-age")).hasCount(2);
      assertThat(page.locator("article .meta .tick")).hasCount(1);
      assertThat(page.locator("article .meta .checks.red")).hasCount(1);
    }
  }
}
