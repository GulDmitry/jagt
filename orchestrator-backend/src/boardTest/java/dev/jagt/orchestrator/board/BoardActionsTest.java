package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardActionsTest extends BoardPageContext {

  @Autowired
  BoardActionsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void revertingAsksFirstAndSaysOnlyTheLastDeployComesOut() throws Exception {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.DEPLOYED).mrUrl("https://host.example/mr/7").build());

    openLiveBoard();
    button(getPage(), "Revert").click();
    String asked = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(asked)
        .startsWith("Revert ABC-1?")
        .contains("This pushes a revert commit to:")
        .contains("alpha → dev")
        .contains("Only the LAST deploy comes out");
    verifyNoInteractions(getCommands());
  }

  @Test
  void clickingAnActionRunsItAndShowsTheSentenceItAnswered() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    FocusPressModel.answers(getCommands());

    openLiveBoard();
    button(getPage(), "Focus").click();

    assertThat(getPage().locator("#toasts .toast"))
        .hasText("Focused ABC-1 — its window is in front.");
    verify(getCommands()).press("ABC-1", TaskAction.FOCUS, null);
  }

  @Test
  void closingTaskAsksBeforeAnythingRuns() throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

    openLiveBoard();
    button(getPage(), "Done").click();
    String asked = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(asked).startsWith("Done ABC-1?");
    verifyNoInteractions(getCommands());
  }

  @Test
  void deployingNamesEveryRepositoryAndTheBranchItWouldBePushedTo() throws Exception {
    getState()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        dev.jagt.orchestrator.task.repo.TaskRepo.of(
                            "alpha", BoardRootModel.ROOT.resolve("ABC-1-alpha").toString()),
                        new dev.jagt.orchestrator.task.repo.TaskRepo(
                            "beta",
                            BoardRootModel.ROOT.resolve("ABC-1-beta").toString(),
                            null,
                            "https://host.example/mr/8")))
                .standing(sb -> sb.lastActiveAt(System.currentTimeMillis()))
                .ticket(tb -> tb.alias("a1"))
                .build());

    openLiveBoard();
    button(getPage(), "Deploy").click();
    String question = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(question)
        .startsWith("Deploy ABC-1?")
        .contains("This merges and pushes:")
        .contains("alpha → dev")
        .contains("beta → dev");
    verifyNoInteractions(getCommands());
  }

  @Test
  void deployingAsksAboutTheBranchesAndAdvisesNothingAboutTheRound() throws Exception {
    replyDraft(BoardRootModel.ROOT)
        .withKey("ABC-1")
        .withText("## thread 1\nagreed, fixed\n")
        .build();
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
                .mrUrl("https://host.example/mr/9")
                .standing(sb -> sb.message("widget layout fixed"))
                .build());

    openLiveBoard();
    assertThat(button(getPage(), "Deploy")).isVisible();
    button(getPage(), "Deploy").click();
    String asked = DialogsModel.dismissedQuestion(getPage());

    org.assertj.core.api.Assertions.assertThat(asked)
        .isEqualTo("Deploy ABC-1?\n\nThis merges and pushes:\nalpha → dev");
    verifyNoInteractions(getCommands());
  }

  @Test
  void refusedActionAlsoSaysTheBoardHasCaughtUp() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.SHIP, null))
        .thenThrow(
            new Refusal(
                Refusal.Code.NOT_AVAILABLE, "Ship is not available for ABC-1 (it is DEPLOYED)"));

    openLiveBoard();
    button(getPage(), "Ship").click();

    assertThat(getPage().locator("#toasts .toast.error"))
        .containsText("Ship is not available for ABC-1 (it is DEPLOYED)");
    assertThat(getPage().locator("#toasts .toast.error"))
        .containsText("The board is up to date now.");
  }

  @Test
  void theKeyboardFocusLeavesTheBoardQuietlyWhenTheActionPressedIsGoneAfterwards() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_POLLING).mrUrl("https://host.example/mr/7").build());
    when(getCommands().press("ABC-1", TaskAction.SWEEP, null))
        .thenAnswer(_ -> {
          getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
          return new Pressed("sweep ABC-1: round unchanged", Outcome.Kind.NOTHING);
        });
    openLiveBoard();

    button(getPage(), "Check review").click();

    assertThat(getPage().locator("#toasts .toast")).hasText("sweep ABC-1: round unchanged");
    assertThat(getPage().locator("#pane button[data-action=sweep]")).hasCount(0);
  }

  @Test
  void checkReviewButtonWearsQuietUntilItIsPressedAgain() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_POLLING).mrUrl("https://host.example/mr/7").build());
    when(getCommands().press("ABC-1", TaskAction.SWEEP, null))
        .thenReturn(new Pressed("sweep ABC-1: round unchanged", Outcome.Kind.NOTHING))
        .thenReturn(new Pressed("sweep ABC-1: relayed", Outcome.Kind.OK));

    openLiveBoard();
    button(getPage(), "Check review").click();
    assertThat(button(getPage(), "Check review"))
        .hasClass(java.util.regex.Pattern.compile("quiet"));

    button(getPage(), "Check review").click();
    assertThat(button(getPage(), "Check review"))
        .not()
        .hasClass(java.util.regex.Pattern.compile("quiet"));
  }

  @Test
  void typedLaunchThatIsRefusedSaysSoInsteadOfSittingThere() {
    when(getLauncher().launchLine(any()))
        .thenThrow(new IllegalArgumentException("No ticket ABC-9 anywhere"));

    openLiveBoard();
    ask(getPage(), "do ABC-9");

    assertThat(getPage().locator("#toasts .toast.error")).containsText("No ticket ABC-9 anywhere");
  }

  @Test
  void clickActsOnTheTaskWhoseCardItIsWhenAnotherTasksAliasReadsLikeItsId() {
    getState()
        .putTask(
            "4",
            TaskStateBuilder.of(
                    "alpha",
                    BoardRootModel.ROOT.resolve("4-alpha").toString(),
                    TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.lastActiveAt(System.currentTimeMillis()))
                .ticket(tb -> tb.alias("41"))
                .build());
    getState()
        .putTask(
            "41",
            TaskStateBuilder.of(
                    "alpha",
                    BoardRootModel.ROOT.resolve("41-alpha").toString(),
                    TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.lastActiveAt(System.currentTimeMillis()))
                .ticket(tb -> tb.alias("42"))
                .build());
    when(getCommands().press("41", TaskAction.SHIP, null))
        .thenReturn(new Pressed("Shipped 41.", Outcome.Kind.OK));

    openLiveBoard();
    getPage()
        .locator(
            "#tasks .row",
            new Page.LocatorOptions().setHas(getPage().locator(".alias:text-is(\"42\")")))
        .locator(".pick")
        .click();
    getPage()
        .locator("#pane article")
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Ship").setExact(true))
        .click();

    assertThat(getPage().locator("#toasts .toast")).hasText("Shipped 41.");
    verify(getCommands(), never()).press("4", TaskAction.SHIP, null);
  }

  @Test
  void refusalIsAnnouncedAsAnAlertAndDismissedByButton() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.SHIP, null))
        .thenThrow(new IllegalStateException("nothing to ship"));

    openLiveBoard();
    button(getPage(), "Ship").click();
    getPage().getByRole(AriaRole.ALERT).getByRole(AriaRole.BUTTON).click();

    assertThat(getPage().locator("#toasts .toast")).hasCount(0);
  }

  @Nested
  class WhileMoveIsInFlight {

    private CountDownLatch sweeping;

    @BeforeEach
    void startSweepingTheFirstTask() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING).mrUrl("https://host.example/mr/7").build());
      sweeping = new CountDownLatch(1);
      when(getCommands().press("ABC-1", TaskAction.SWEEP, null))
          .thenAnswer(_ -> {
            sweeping.await(10, TimeUnit.SECONDS);
            return new Pressed("sweep ABC-1: checks success", Outcome.Kind.OK);
          });
    }

    @Test
    void moveInFlightLocksTheButtonsThatWriteAndLeavesTheLookOnlyOnesClickable() throws Exception {
      openLiveBoard();
      button(getPage(), "Check review").click();

      try {
        assertThat(button(getPage(), "Focus")).isEnabled();
        assertThat(button(getPage(), "Code")).isEnabled();
        assertThat(button(getPage(), "Diff")).isEnabled();
        assertThat(button(getPage(), "Ship")).isDisabled();
        assertThat(button(getPage(), "Restart agent")).isDisabled();
      } finally {
        sweeping.countDown();
      }
    }

    @Test
    void lookOnlyClickThatFinishesLeavesTheLockOfTheMoveStillRunning() throws Exception {
      when(getCommands().press("ABC-1", TaskAction.DIFF, null))
          .thenReturn(new Pressed("Opened the diff for ABC-1.", Outcome.Kind.OK));

      openLiveBoard();
      button(getPage(), "Check review").click();

      try {
        getPage()
            .waitForResponse(
                response ->
                    response.url().endsWith("/api/tasks")
                        && "GET".equals(response.request().method()),
                () -> button(getPage(), "Diff").click());

        assertThat(button(getPage(), "Ship")).isDisabled();
      } finally {
        sweeping.countDown();
      }
    }

    @Test
    void typedMoveIsRefusedWhileAnotherOneIsStillRunningOnTheSameTask() throws Exception {
      openLiveBoard();
      button(getPage(), "Check review").click();

      try {
        ask(getPage(), "ship a1");

        assertThat(getPage().locator("#toasts .toast.error")).containsText("already running sweep");
        verify(getCommands(), never()).press("ABC-1", TaskAction.SHIP, null);
      } finally {
        sweeping.countDown();
      }
    }
  }
}
