package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestStalledPollTaskBuilder.stalledPollTask;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.ticket.Keeps;
import java.util.Objects;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardWorkspaceTest extends BoardPageContext {

  @Autowired
  BoardWorkspaceTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class WaitingBandAndGroups {
    @Test
    void taskWaitingOnTheHumanKeepsItsPlaceInItsProjectGroup() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .build());
      openLiveBoard();
      assertThat(getPage().locator("#tasks .group.project .alias"))
          .hasText(new String[] {"a1", "a2"});
      assertThat(getPage().locator("#pane article .alias")).hasText("a2");
    }

    @Test
    void groupsTheTasksByProjectNameWhateverTaskCameFirst() {
      getState()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of(
                      "beta",
                      BoardRootModel.ROOT.resolve("ABC-1-beta").toString(),
                      TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("a1"))
                  .build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      assertThat(getPage().locator("#tasks .group.project .alias"))
          .hasText(new String[] {"a2", "a1"});
    }

    @Test
    void theTabsTitleCountsTheTasksWaitingOnTheHuman() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openBoard();

      assertThat(getPage()).hasTitle("(1) jagt");
    }

    @Test
    @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
    void shelvedTaskStandsInTheClosedShelfGroupAtTheListsEnd() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.keeps(Keeps.none().withShelved(true)))
                  .build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();

      assertThat(getPage().locator("#tasks .group")).hasCount(2);
      assertThat(getPage().locator("#tasks .group.project .alias")).hasText("a2");
      assertThat(getPage().locator("#tasks details.shelf .group-head")).containsText("1");
      assertThat(getPage().locator("#tasks details.shelf .alias")).isHidden();
      getPage().locator("#tasks details.shelf summary").click();
      assertThat(getPage().locator("#tasks details.shelf .alias")).hasText("a1");
    }

    @Test
    @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
    void shelfHoldingTheSelectedTaskIsOpen(Page page) {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.keeps(Keeps.none().withShelved(true)))
                  .build());
      page.navigate("http://localhost:" + getPort() + "/?task=a1");

      assertThat(page.locator("#tasks details.shelf .alias")).hasText("a1");
    }

    @Test
    @Tag("scenario:board-workspace/a-shelved-task-gets-news")
    void shelfHeaderWearsTheMarkOfShelvedTaskWaitingOnTheHuman() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .ticket(tb -> tb.keeps(Keeps.none().withShelved(true)))
                  .build());
      openLiveBoard();

      assertThat(getPage().locator("#tasks details.shelf summary .badge")).hasCount(1);
      assertThat(getPage().locator("#tasks .group.project")).hasCount(0);
    }

    @Test
    void flaggedRowLeadsItsGroup() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();

      getPage().locator("#pane button.flag").click();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a2", "a1"});
      Object mark =
          getPage()
              .locator("#tasks .row.flagged .alias")
              .evaluate("el => getComputedStyle(el, '::after').content");
      org.assertj.core.api.Assertions.assertThat(mark).isEqualTo("\"⚑\"");
    }

    @Test
    void aliasChipShowsNoMarkWhenFlagIsCleared() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      getPage().locator("#pane button.flag").click();

      getPage().locator("#pane button.flag").click();

      assertThat(getPage().locator("#tasks .row.flagged")).hasCount(0);
    }
  }

  @Nested
  class RowOpenAndFocus {
    @Test
    void pickingRowOpensThatTaskInThePane() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();

      getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();

      assertThat(getPage().locator("#pane article .alias")).hasText("a2");
      assertThat(getPage().locator("#tasks .row.selected .alias")).hasText("a2");
    }

    @Test
    void theNextKeyOpensTheNextTaskWaitingOnTheHuman() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      getState()
          .putTask(
              "ABC-3",
              alphaTask("ABC-3", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .build());
      openBoard();
      assertThat(getPage().locator("#pane article .alias")).hasText("a1");

      getPage().keyboard().press("n");

      assertThat(getPage().locator("#pane article .alias")).hasText("a3");
    }

    @Test
    void theRowsOwnFocusActsOnItsTaskWithoutOpeningIt() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      when(getCommands().press("ABC-2", TaskAction.FOCUS, null))
          .thenReturn(new Pressed("Focused ABC-2.", Outcome.Kind.OK));
      openLiveBoard();

      getPage().getByLabel("Focus a2", new Page.GetByLabelOptions().setExact(true)).click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Focused ABC-2.");
      verify(getCommands()).press("ABC-2", TaskAction.FOCUS, null);
      assertThat(getPage().locator("#pane article .alias")).hasText("a1");
    }

    @Test
    void theOpenTaskStaysInViewWhileTheListScrolls(Page page) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-3", alphaTask("ABC-3", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-4", alphaTask("ABC-4", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-5", alphaTask("ABC-5", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-6", alphaTask("ABC-6", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-7", alphaTask("ABC-7", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-8", alphaTask("ABC-8", TaskStatus.IN_PROGRESS).build());
      page.setViewportSize(1280, 360);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("#tasks .row")).hasCount(8);

      page.locator("#tasks .row").last().scrollIntoViewIfNeeded();

      assertThat(page.locator("#pane article"))
          .isInViewport(
              new com.microsoft.playwright.assertions.LocatorAssertions.IsInViewportOptions()
                  .setRatio(1));
    }

    @Test
    void tabReachesTheOpenTaskPastOneRowWhileTheKeysWalkTheRest() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-3", alphaTask("ABC-3", TaskStatus.IN_PROGRESS).build());
      openBoard();
      assertThat(getPage().locator("#tasks .row")).hasCount(3);
      getPage().locator("#tasks .row.selected .pick").focus();

      getPage().keyboard().press("j");
      assertThat(getPage().locator("#tasks .row:has-text(\"a2\") .pick")).isFocused();
      getPage().keyboard().press("Tab");
      getPage().keyboard().press("Tab");

      assertThat(getPage().locator("#pane button.flag")).isFocused();
    }

    @Test
    void linkedTaskStaysOpenOnceItsFilterIsCleared(Page page) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      page.navigate("http://localhost:" + getPort() + "/?task=a2");
      assertThat(page.locator("#tasks .row")).hasCount(1);

      page.locator("#filter").press("Escape");

      assertThat(page.locator("#tasks .row")).hasCount(2);
      assertThat(page.locator("#pane article .alias")).hasText("a2");
    }

    @Test
    void theFilterBoxShowsItHoldsTheFocusWhenSlashMovesItThere() {
      openLiveBoard();

      getPage().keyboard().press("/");

      assertThat(getPage().locator(".search:focus-within"))
          .hasCSS("border-top-color", "rgb(29, 78, 216)");
    }
  }

  @Nested
  class RowBoldState {
    @Test
    void rowWhoseStatusMovedWhileItWasClosedIsBoldUntilItIsOpened() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openBoard();
      assertThat(getPage().locator("#tasks .row")).hasCount(2);

      getState()
          .putTask(
              "ABC-2",
              getState()
                  .task("ABC-2")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "done", getBreakable().nowMillis()));

      assertThat(getPage().locator("#tasks .row-title.changed")).hasCount(1);
      getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(getPage().locator("#tasks .row-title.changed")).hasCount(0);
    }

    @Test
    void boardStillListsTasksWhenTheBrowserBlocksItsStorage(Page page) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      page.addInitScript(
          "Storage.prototype.getItem = () => { throw new Error('blocked'); };"
              + " Storage.prototype.setItem = () => { throw new Error('blocked'); };");
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("#tasks .row")).hasCount(1);

      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());

      assertThat(page.locator("#tasks .row")).hasCount(2);
    }

    @Test
    void rowThatMovedWhileThePageWasClosedIsBoldWhenItOpensAgain(Page first, Page again) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      first.navigate("http://localhost:" + getPort() + "/");
      assertThat(first.locator("#tasks .row")).hasCount(2);
      getPages().retire(first);

      getState()
          .putTask(
              "ABC-2",
              getState()
                  .task("ABC-2")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "done", getBreakable().nowMillis()));
      again.navigate("http://localhost:" + getPort() + "/");

      assertThat(again.locator("#tasks .row-title.changed")).hasCount(1);
    }

    @Test
    void pollThatStoppedRingsTheRowOfTaskThatIsNotOpen() {
      getState()
          .putTask(
              "ABC-1", stalledPollTask(BoardRootModel.ROOT, getBreakable().nowMillis()).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openBoard();

      getPage().locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(getPage().locator("#pane article .alias")).hasText("a2");
      assertThat(getPage().locator("#tasks .row:has-text(\"a1\") .status.stalled")).hasCount(1);
    }

    @Test
    void taskNarrowWindowNeverOpenedTurnsBoldWhenItMoves(Page page) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      page.setViewportSize(800, 900);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("#tasks .row")).hasCount(1);

      getState()
          .putTask(
              "ABC-1",
              getState()
                  .task("ABC-1")
                  .orElseThrow()
                  .withStatus(TaskStatus.IN_PROGRESS, "back to work", getBreakable().nowMillis()));

      assertThat(page.locator("#tasks .row-title.changed")).hasCount(1);
    }
  }

  @Nested
  class NarrowWindow {
    @Test
    void anEmptyBoardLeavesNoGapAboveItsWords() {
      openBoard();

      assertThat(getPage().locator("#empty")).isVisible();
      org.assertj.core.api.Assertions.assertThat(
              Objects.requireNonNull(getPage().locator("#board").boundingBox()).height)
          .isLessThan(1);
    }

    @Test
    void narrowWindowShowsTheListOrTheOpenTaskAndGoesBack(Page page) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      page.setViewportSize(800, 900);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("#pane")).isHidden();

      page.locator("#tasks .row .pick").click();
      assertThat(page.locator("#tasks")).isHidden();
      page.locator("#pane .back").click();

      assertThat(page.locator("#tasks")).isVisible();
      assertThat(page.locator("#pane")).isHidden();
    }

    @Test
    void escapeClosesThePaletteButLeavesTheOpenTaskOnNarrowWindow(Page page) {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      page.setViewportSize(800, 900);
      page.navigate("http://localhost:" + getPort() + "/");
      page.locator("#tasks .row .pick").click();
      page.keyboard().press("Control+k");
      assertThat(page.locator("#palette")).isVisible();

      page.keyboard().press("Escape");

      assertThat(page.locator("#palette")).isHidden();
      assertThat(page.locator("#pane")).isVisible();
    }
  }
}
