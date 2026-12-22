package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardReportsTest extends BoardPageContext {

  @Autowired
  BoardReportsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class WhileTheStatsReportIsOpenAndTheRepliesAnswerIsHeld {

    private Page page;
    private List<Route> held;

    @BeforeEach
    void openStatsOverHeldRepliesAnswer() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-7")
          .withText("## thread 1\nFIXED - The first round.\n")
          .build();
      putReviewTask("ABC-7");
      page = openLiveBoard();
      held = new CopyOnWriteArrayList<>();
      page.route(Pattern.compile("/api/commands/replies\\?about=a7$"), held::add);
      page.waitForRequest(
          Pattern.compile("/api/commands/replies\\?about=a7$"), () -> ask(page, "replies a7"));
      page.locator("#reports-toggle").click();
      page.locator("#show-stats").click();
      assertThat(page.locator("#report-title")).containsText("stats");
    }

    @Test
    void reportOpenedEarlierThatFailsAfterLaterOneOpenedRaisesNoError() {
      page.waitForRequestFinished(
          new Page.WaitForRequestFinishedOptions()
              .setPredicate(request -> request.url().endsWith("about=a7")),
          () ->
              held.get(0)
                  .fulfill(
                      new Route.FulfillOptions()
                          .setStatus(500)
                          .setBody("{\"error\":\"too late\"}")));
      page.evaluate(
          "() => new Promise(done => setTimeout(() => requestAnimationFrame(() => done(true))))");

      assertThat(page.locator("#toasts .toast.error")).hasCount(0);
    }

    @Test
    void reportOpenedLastStaysOnScreenWhenAnEarlierOneAnswersAfterIt() {
      page.waitForRequestFinished(
          new Page.WaitForRequestFinishedOptions()
              .setPredicate(request -> request.url().endsWith("about=a7")),
          () -> held.get(0).resume());
      page.evaluate(
          "() => new Promise(done => setTimeout(() => requestAnimationFrame(() => done(true))))");

      org.assertj.core.api.Assertions.assertThat(page.locator("#report-body").textContent())
          .doesNotContain("The first round.");
    }
  }

  @Nested
  class ReportButtonsAndTabs {
    @Test
    void theLogButtonKeepsItsNameAndCarriesTheLastMessageInItsHover() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      FocusPressModel.answers(getCommands());

      openLiveBoard();
      button(getPage(), "Focus").click();

      assertThat(getPage().locator("#show-log")).hasText("log");
      assertThat(getPage().locator("#show-log"))
          .hasAttribute("data-tip", Pattern.compile("Focused ABC-1 — its window is in front."));
    }

    @Test
    void reportThatAnswersForOneTaskGetsNoButtonInTheBarOfReports() {
      openLiveBoard();

      assertThat(getPage().locator("#show-stats")).hasCount(1);
      assertThat(getPage().locator("#show-replies")).hasCount(0);
    }

    @Test
    void draftedRepliesLiveOnTheirTabAndTheCardCarriesNoRepliesButton() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-20")
          .withText("## thread 1\nagreed, fixed\n")
          .build();
      putReviewTask("ABC-20");

      openLiveBoard();
      getPage().locator("#pane .tabs button[data-tab=round]").click();

      assertThat(getPage().locator("#pane .round")).containsText("agreed, fixed");
      assertThat(getPage().locator("article .offer")).hasCount(0);
    }

    @Test
    void noRepliesButtonShowsOnTheCardWhileTheVerbsAreStillArriving(Page page) throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-19")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-19");
      List<Route> verbs = new java.util.ArrayList<>();
      page.route("**/api/commands", verbs::add);

      page.navigate("http://localhost:" + getPort() + "/");

      assertThat(page.locator("#pane article .alias")).hasText("a19");
      assertThat(page.locator("article .offer")).hasCount(0);
    }
  }

  @Nested
  class ReportTitlesAndLinks {
    @Test
    void reportsOwnLinksAreFollowableAndNothingElseBecomesOne() throws IOException {
      Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-6-alpha"));
      Files.writeString(
          worktree.resolve("review_replies.md"),
          """
          ## thread 1
          > see https://host.example/mr/7#note_8708.
          FIXED - javascript:alert(1) stays text.
          """);
      putReviewTask("ABC-6");

      openLiveBoard();
      ask(getPage(), "replies a6");

      assertThat(getPage().locator("#report-body a"))
          .hasAttribute("href", "https://host.example/mr/7#note_8708");
      assertThat(getPage().locator("#report-body")).containsText("javascript:alert(1) stays text.");
      assertThat(getPage().locator("#report-body a")).hasCount(1);
    }

    @Test
    void reportThatCouldNotBeReadSaysTheSentenceOfTheRefusalRatherThanItsWireShape()
        throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-16")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-16");
      doThrow(new IllegalStateException("the round file is not readable"))
          .when(getReplies())
          .render("a16");

      openLiveBoard();
      ask(getPage(), "replies a16");

      assertThat(getPage().locator("#toasts .toast.error"))
          .hasText("the round file is not readable");
    }

    @Test
    void reportAboutTaskThatIsGoneSaysTheBoardIsUpToDateNow() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-18")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-18");
      doThrow(Refusal.noSuchTask("a18")).when(getReplies()).render("a18");
      openLiveBoard();

      ask(getPage(), "replies a18");

      assertThat(getPage().locator("#toasts .toast.error"))
          .containsText("The board is up to date now.");
    }

    @Test
    void reportAboutOneTaskIsTitledByBothTheNamesItAnswersTo() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-7")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-7");

      openLiveBoard();
      ask(getPage(), "replies a7");

      assertThat(getPage().locator("#report-title")).hasText("replies a7 · ABC-7");
    }

    @Test
    void reportTypedBeforeTheBoardArrivedIsStillTitledByBothNamesOfItsTask(Page page)
        throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-21")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-21");
      List<Route> board = new java.util.concurrent.CopyOnWriteArrayList<>();
      page.route("**/api/tasks", board::add);
      page.navigate("http://localhost:" + getPort() + "/");
      page.waitForCondition(() -> !board.isEmpty());
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));

      ask(page, "replies a21");
      board.forEach(Route::resume);

      assertThat(page.locator("#report-title")).hasText("replies a21 · ABC-21");
    }

    @Test
    void reportIsNamedToScreenReaderByItsTitle() throws IOException {
      replyDraft(BoardRootModel.ROOT)
          .withKey("ABC-7")
          .withText("## thread 1\nFIXED - Renamed it.\n")
          .build();
      putReviewTask("ABC-7");

      openLiveBoard();
      ask(getPage(), "replies a7");

      assertThat(
              getPage()
                  .getByRole(
                      AriaRole.DIALOG, new Page.GetByRoleOptions().setName("replies a7 · ABC-7")))
          .isVisible();
    }
  }

  @Nested
  class ReportDialogBehaviour {
    @Test
    void reportClosesWhenTheDimmedAreaAroundItIsClicked() {
      openLiveBoard();
      getPage().locator("#reports-toggle").click();
      getPage().locator("#show-activity").click();
      assertThat(getPage().locator("#report")).isVisible();

      getPage().mouse().click(4, 4);

      assertThat(getPage().locator("#report")).isHidden();
    }

    @Test
    void theShortcutsLeaveTheBoardAloneWhileReportIsOpen() {
      openLiveBoard();
      getPage().locator("#reports-toggle").click();
      getPage().locator("#show-activity").click();
      assertThat(getPage().locator("#report")).isVisible();
      getPage().keyboard().press("Control+k");
      getPage().locator("#close-report").click();

      assertThat(getPage().locator("#palette")).isHidden();
    }

    @Test
    void reportSurvivesSelectionThatStartedInsideItAndEndedOutside() {
      openLiveBoard();
      getPage().locator("#reports-toggle").click();
      getPage().locator("#show-activity").click();

      getPage().locator("#report-body").hover();
      getPage().mouse().down();
      getPage().mouse().move(4, 4);
      getPage().mouse().up();

      assertThat(getPage().locator("#report")).isVisible();
    }
  }

  @Nested
  class LogsAndHelp {
    @Test
    void helpAlsoSaysWhatTheBoardsOwnMarksMean() {
      openLiveBoard();
      getPage().locator("#reports-toggle").click();
      getPage().locator("#show-help").click();

      assertThat(getPage().locator("#report")).isVisible();
      assertThat(getPage().locator("#report-section .legend button.again")).hasText("Deploy");
      assertThat(getPage().locator("#report-section .legend .checks.red")).hasCount(1);
      assertThat(getPage().locator("#report-section .legend .tabs .badge.required")).hasText("new");
      assertThat(getPage().locator("#report-section .legend a.id")).hasCount(1);
      assertThat(getPage().locator("#report-section .legend .repos .tick")).hasCount(1);
    }

    @Test
    void theTailReportListsTheNewestLineFirstAndColoursFailuresDanger() {
      openLiveBoard();
      getPage()
          .route(
              Pattern.compile(".*/api/commands/tail.*"),
              route ->
                  route.fulfill(
                      new Route.FulfillOptions()
                          .setContentType("text/plain")
                          .setBody(
                              """
                              the last 2 lines of jagt-backend.log (UTC):
                              11-25 09:00:01 INFO started
                              11-25 09:00:02 ERROR deploy failed\
                              """)));

      ask(getPage(), "tail");

      assertThat(getPage().locator("#report-body .log-line"))
          .hasText(new Pattern[] {Pattern.compile("deploy failed"), Pattern.compile("started")});
      assertThat(getPage().locator("#report-body .log-line.danger")).hasCount(1);
      assertThat(getPage().locator("#report-body .log-head")).containsText("jagt-backend.log");
    }

    @Test
    void theSessionLogListsTheNewestMessageFirst() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      when(getCommands().press("ABC-1", TaskAction.FOCUS, null))
          .thenReturn(new Pressed("Focused ABC-1.", Outcome.Kind.OK))
          .thenReturn(new Pressed("Focused ABC-1 again.", Outcome.Kind.OK));
      openLiveBoard();
      button(getPage(), "Focus").click();
      button(getPage(), "Focus").click();

      getPage().locator("#show-log").click();

      assertThat(getPage().locator("#report-body .log-line"))
          .hasText(
              new Pattern[] {
                Pattern.compile("Focused ABC-1 again."), Pattern.compile("Focused ABC-1\\.")
              });
    }

    @Test
    void aPressedVerbToastAndLogRowNameItsTaskAndTheKeyOpensItInNewTab() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      when(getCommands().press("ABC-1", TaskAction.FOCUS, null))
          .thenReturn(new Pressed("Focused ABC-1.", Outcome.Kind.OK));
      openLiveBoard();

      button(getPage(), "Focus").click();
      getPage().locator("#show-log").click();

      assertThat(getPage().locator("#toasts a.task-link")).hasText("a1 ABC-1");
      assertThat(getPage().locator("#report-body .log-line a.task-link")).hasText("a1 ABC-1");

      try (Page opened =
          getPage()
              .context()
              .waitForPage(() -> getPage().locator("#report-body a.task-link").click())) {
        org.assertj.core.api.Assertions.assertThat(opened.url()).endsWith("?task=ABC-1");
      }
    }

    @Test
    void aGlobalCommandToastAndLogRowNameNoTask() {
      openLiveBoard();

      ask(getPage(), "unstop");
      getPage().locator("#show-log").click();

      assertThat(getPage().locator("#toasts .toast")).hasCount(1);
      assertThat(getPage().locator("#toasts a.task-link")).hasCount(0);
      assertThat(getPage().locator("#report-body .log-line")).hasCount(1);
      assertThat(getPage().locator("#report-body a.task-link")).hasCount(0);
    }
  }
}
