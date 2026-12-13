package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardIdleInputTest extends BoardPageContext {

  @Autowired
  BoardIdleInputTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void escapeWithNothingElseOpenLeavesTheOpenTaskOnNarrowWindow(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    page.setViewportSize(800, 900);
    page.navigate("http://localhost:" + getPort() + "/");
    page.locator("#tasks .row .pick").click();
    assertThat(page.locator("#pane")).isVisible();

    page.keyboard().press("Escape");

    assertThat(page.locator("#pane")).isHidden();
    assertThat(page.locator("#tasks")).isVisible();
  }

  @Test
  void clickInsideAReportOutsideEveryTaskLinkLeavesTheReportOpen() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-stats").click();
    assertThat(getPage().locator("#report")).isVisible();

    getPage().locator("#report-body").dispatchEvent("click");

    assertThat(getPage().locator("#report")).isVisible();
  }

  @Test
  void clickOnTheReportsMenuBesideItsButtonsKeepsTheMenuOpen() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();

    getPage().locator("#reports").dispatchEvent("click");

    assertThat(getPage().locator("#reports")).isVisible();
  }

  @Test
  void pressingAnywhereOutsideTheOpenReportsMenuClosesIt() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    assertThat(getPage().locator("#reports")).isVisible();

    getPage().locator("#filter").click();

    assertThat(getPage().locator("#reports")).isHidden();
  }

  @Test
  void clickOnTheSeparatorBetweenPhasesFiltersNothing() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openLiveBoard();

    getPage().locator("#phases .sep").first().dispatchEvent("click");

    assertThat(getPage().locator("#phases button[aria-pressed=true]")).hasCount(0);
  }

  @Test
  void clickBesideTheRunButtonOfTheJobsTableRunsNothing() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();

    getPage().locator("table.jobs").first().dispatchEvent("click");

    assertThat(getPage().locator("#toasts .toast")).hasCount(0);
  }

  @Test
  void jobRunTheServerRefusesIsToastedAsAnError() {
    openLiveBoard();
    getPage()
        .route(
            Pattern.compile("/api/commands/run\\?about=breakable$"),
            route ->
                route.fulfill(
                    new Route.FulfillOptions()
                        .setStatus(409)
                        .setContentType("application/json")
                        .setBody("{\"message\":\"already running\"}")));
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();

    getPage().locator("table.jobs button[data-job=breakable]").click();

    assertThat(getPage().locator("#toasts .toast.error")).isVisible();
  }

  @Test
  void blankLineAtTheSessionTabIsNeverSaidWhileTheNextLineIs() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(Optional.of("compiling"));
    when(getTyping().say("ABC-1", "go")).thenReturn("Said to the agent.");
    openBoard();

    getPage().locator("#pane .dock .say input").fill("   ");
    getPage().locator("#pane .dock .say input").press("Enter");
    getPage().locator("#pane .dock .say input").fill("go");
    getPage().locator("#pane .dock .say input").press("Enter");

    assertThat(getPage().locator("#toasts .toast")).hasText("Said to the agent.");
    verify(getTyping(), never()).say("ABC-1", "");
  }

  @Test
  void keyButtonOnTheSessionTabPressesThatKeyInTheSession() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    WindowStream.WindowView view = mock(WindowStream.WindowView.class);
    when(getStreams().ofTask(eq("ABC-1"), anyInt(), anyInt(), any())).thenReturn(Optional.of(view));
    when(getTyping().press("ABC-1", WindowInput.Key.ENTER)).thenReturn("Pressed Enter.");
    openBoard();
    getPage().locator("#pane .tabs button[data-tab=session]").click();

    getPage().locator("#pane .keys button[data-press=ENTER]").click();

    verify(getTyping(), timeout(5000)).press("ABC-1", WindowInput.Key.ENTER);
  }

  @Test
  void blankLineAtAnOpenRoundIsNeverSaidWhileTheNextLineIs() throws IOException {
    replyDraft(FakeBoardRoot.ROOT)
        .withKey("ABC-5")
        .withText("## thread 1\nFIXED - Renamed it.\n")
        .build();
    putReviewTask("ABC-5");
    when(getTyping().say("a5", "go")).thenReturn("Said to the agent.");
    openLiveBoard();
    ask(getPage(), "replies a5");

    getPage().locator("#say").fill("  ");
    getPage().locator("#say").press("Enter");
    getPage().locator("#say").fill("go");
    getPage().locator("#say").press("Enter");

    assertThat(getPage().locator("#said")).isVisible();
    verify(getTyping(), never()).say(eq("a5"), eq(""));
  }

  @Test
  void taskWithoutAliasIsNamedByADashOnTheRowAndTheCard() {
    getState()
        .putTask(
            "ABC-7",
            TaskStateBuilder.of(
                    "alpha",
                    FakeBoardRoot.ROOT.resolve("ABC-7-alpha").toString(),
                    TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.lastActiveAt(System.currentTimeMillis()))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("#tasks .row .alias")).hasText("-");
    assertThat(getPage().locator("#pane article .alias")).hasText("-");
  }

  @Test
  void verbTypedForATaskThatCannotTakeItSendsNothing() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openLiveBoard();

    getPage()
        .waitForRequest(
            request -> "POST".equals(request.method()), () -> ask(getPage(), "revert a1"));

    assertThat(getPage().locator("#tasks .row .alias")).hasText("a1");
    verifyNoInteractions(getCommands());
  }
}
