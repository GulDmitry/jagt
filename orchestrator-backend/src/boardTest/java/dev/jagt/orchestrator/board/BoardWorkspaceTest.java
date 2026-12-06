package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Objects;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardWorkspaceTest extends BoardPageContext {

  @Autowired
  BoardWorkspaceTest(BreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class WaitingBandAndGroups {
    @Test
    void taskWaitingOnTheHumanStandsFirstInItsOwnBand() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.CI_FAILED).build());
      openLiveBoard();
      assertThat(page.locator("#tasks .row .alias")).hasText(new String[] {"a2", "a1"});
      assertThat(page.locator("#tasks .group.yours .alias")).hasText(new String[] {"a2"});
      assertThat(page.locator("#pane article .alias")).hasText("a2");
    }

    @Test
    void groupsTheTasksByProjectNameWhateverTaskCameFirst() {
      state.putTask(
          "ABC-1",
          TaskState.builder("beta", root.resolve("ABC-1-beta").toString(), TaskStatus.IN_PROGRESS)
              .alias("a1")
              .lastActiveAt(System.currentTimeMillis())
              .build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      assertThat(page.locator("#tasks .group.project .alias")).hasText(new String[] {"a2", "a1"});
    }

    @Test
    void theTabsTitleCountsTheTasksWaitingOnTheHuman() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openBoard();

      assertThat(page).hasTitle("(1) jagt");
    }

    @Test
    void rowWaitingOnTheHumanNamesItsProjectWhereSeveralShareTheBand() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask(
          "ABC-2",
          TaskState.builder("beta", root.resolve("ABC-2-beta").toString(), TaskStatus.IN_PROGRESS)
              .alias("b2")
              .lastActiveAt(System.currentTimeMillis())
              .build());
      openBoard();

      assertThat(page.locator("#tasks .group.yours .row-facts")).containsText("alpha");
      assertThat(page.locator("#tasks .group.project .row-facts")).not().containsText("beta");
    }

    @Test
    void flaggedRowLeadsItsGroup() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      page.locator("#tasks .row:has-text(\"a2\") .pick").click();

      page.locator("#pane button.flag").click();

      assertThat(page.locator("#tasks .row .alias")).hasText(new String[] {"a2", "a1"});
      Object mark =
          page.locator("#tasks .row.flagged .alias")
              .evaluate("el => getComputedStyle(el, '::after').content");
      org.assertj.core.api.Assertions.assertThat(mark).isEqualTo("\"⚑\"");
    }

    @Test
    void aliasChipShowsNoMarkWhenFlagIsCleared() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      page.locator("#pane button.flag").click();

      page.locator("#pane button.flag").click();

      assertThat(page.locator("#tasks .row.flagged")).hasCount(0);
    }
  }

  @Nested
  class RowOpenAndFocus {
    @Test
    void pickingRowOpensThatTaskInThePane() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();

      page.locator("#tasks .row:has-text(\"a2\") .pick").click();

      assertThat(page.locator("#pane article .alias")).hasText("a2");
      assertThat(page.locator("#tasks .row.selected .alias")).hasText("a2");
    }

    @Test
    void theNextKeyOpensTheNextTaskWaitingOnTheHuman() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-3", alphaTask("ABC-3", TaskStatus.CI_FAILED).build());
      openBoard();
      assertThat(page.locator("#pane article .alias")).hasText("a1");

      page.keyboard().press("n");

      assertThat(page.locator("#pane article .alias")).hasText("a3");
    }

    @Test
    void theRowsOwnFocusActsOnItsTaskWithoutOpeningIt() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      when(commands.press("ABC-2", TaskAction.FOCUS, null))
          .thenReturn(new Pressed("Focused ABC-2.", Outcome.Kind.OK));
      openLiveBoard();

      page.getByLabel("Focus a2", new Page.GetByLabelOptions().setExact(true)).click();

      assertThat(page.locator("#toasts .toast")).hasText("Focused ABC-2.");
      verify(commands).press("ABC-2", TaskAction.FOCUS, null);
      assertThat(page.locator("#pane article .alias")).hasText("a1");
    }

    @Test
    void theOpenTaskStaysInViewWhileTheListScrolls() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-3", alphaTask("ABC-3", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-4", alphaTask("ABC-4", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-5", alphaTask("ABC-5", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-6", alphaTask("ABC-6", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-7", alphaTask("ABC-7", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-8", alphaTask("ABC-8", TaskStatus.IN_PROGRESS).build());
      try (Page page = session.newPage()) {
        page.setViewportSize(1280, 360);
        page.navigate("http://localhost:" + port + "/");
        assertThat(page.locator("#tasks .row")).hasCount(8);

        page.locator("#tasks .row").last().scrollIntoViewIfNeeded();

        assertThat(page.locator("#pane article"))
            .isInViewport(
                new com.microsoft.playwright.assertions.LocatorAssertions.IsInViewportOptions()
                    .setRatio(1));
      }
    }

    @Test
    void tabReachesTheOpenTaskPastOneRowWhileTheKeysWalkTheRest() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      state.putTask("ABC-3", alphaTask("ABC-3", TaskStatus.IN_PROGRESS).build());
      openBoard();
      assertThat(page.locator("#tasks .row")).hasCount(3);
      page.locator("#tasks .row.selected .pick").focus();

      page.keyboard().press("j");
      assertThat(page.locator("#tasks .row:has-text(\"a2\") .pick")).isFocused();
      page.keyboard().press("Tab");
      page.keyboard().press("Tab");

      assertThat(page.locator("#pane button.flag")).isFocused();
    }

    @Test
    void linkedTaskStaysOpenOnceItsFilterIsCleared() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      try (Page page = session.newPage()) {
        page.navigate("http://localhost:" + port + "/?task=a2");
        assertThat(page.locator("#tasks .row")).hasCount(1);

        page.locator("#filter").press("Escape");

        assertThat(page.locator("#tasks .row")).hasCount(2);
        assertThat(page.locator("#pane article .alias")).hasText("a2");
      }
    }

    @Test
    void theFilterBoxShowsItHoldsTheFocusWhenSlashMovesItThere() {
      openLiveBoard();

      page.keyboard().press("/");

      assertThat(page.locator(".search:focus-within"))
          .hasCSS("border-top-color", "rgb(29, 78, 216)");
    }
  }

  @Nested
  class RowBoldState {
    @Test
    void rowWhoseStatusMovedWhileItWasClosedIsBoldUntilItIsOpened() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openBoard();
      assertThat(page.locator("#tasks .row")).hasCount(2);

      state.putTask(
          "ABC-2",
          state
              .task("ABC-2")
              .orElseThrow()
              .withStatus(TaskStatus.REVIEW_PENDING, "done", System.currentTimeMillis()));

      assertThat(page.locator("#tasks .row-title.changed")).hasCount(1);
      page.locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(page.locator("#tasks .row-title.changed")).hasCount(0);
    }

    @Test
    void boardStillListsTasksWhenTheBrowserBlocksItsStorage() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      try (Page page = session.newPage()) {
        page.addInitScript(
            "Storage.prototype.getItem = () => { throw new Error('blocked'); };"
                + " Storage.prototype.setItem = () => { throw new Error('blocked'); };");
        page.navigate("http://localhost:" + port + "/");
        assertThat(page.locator("#tasks .row")).hasCount(1);

        state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());

        assertThat(page.locator("#tasks .row")).hasCount(2);
      }
    }

    @Test
    void rowThatMovedWhileThePageWasClosedIsBoldWhenItOpensAgain() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      try (var first = session.newPage()) {
        first.navigate("http://localhost:" + port + "/");
        assertThat(first.locator("#tasks .row")).hasCount(2);
      }

      state.putTask(
          "ABC-2",
          state
              .task("ABC-2")
              .orElseThrow()
              .withStatus(TaskStatus.REVIEW_PENDING, "done", System.currentTimeMillis()));
      try (Page again = session.newPage()) {
        again.navigate("http://localhost:" + port + "/");

        assertThat(again.locator("#tasks .row-title.changed")).hasCount(1);
      }
    }

    @Test
    void pollThatStoppedRingsTheRowOfTaskThatIsNotOpen() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host.example/mr/7")
              .mrCreatedAt(System.currentTimeMillis() - java.time.Duration.ofDays(9).toMillis())
              .pipelineStatus("failed")
              .lastPolledAt(System.currentTimeMillis())
              .build());
      state.putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openBoard();

      page.locator("#tasks .row:has-text(\"a2\") .pick").click();
      assertThat(page.locator("#pane article .alias")).hasText("a2");
      assertThat(page.locator("#tasks .row:has-text(\"a1\") .status.stalled")).hasCount(1);
    }

    @Test
    void taskNarrowWindowNeverOpenedTurnsBoldWhenItMoves() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.CI_FAILED).build());
      try (Page page = session.newPage()) {
        page.setViewportSize(800, 900);
        page.navigate("http://localhost:" + port + "/");
        assertThat(page.locator("#tasks .row")).hasCount(1);

        state.putTask(
            "ABC-1",
            state
                .task("ABC-1")
                .orElseThrow()
                .withStatus(TaskStatus.IN_PROGRESS, "back to work", System.currentTimeMillis()));

        assertThat(page.locator("#tasks .row-title.changed")).hasCount(1);
      }
    }
  }

  @Nested
  class NarrowWindow {
    @Test
    void anEmptyBoardLeavesNoGapAboveItsWords() {
      openBoard();

      assertThat(page.locator("#empty")).isVisible();
      org.assertj.core.api.Assertions.assertThat(
              Objects.requireNonNull(page.locator("#board").boundingBox()).height)
          .isLessThan(1);
    }

    @Test
    void narrowWindowShowsTheListOrTheOpenTaskAndGoesBack() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      try (Page page = session.newPage()) {
        page.setViewportSize(800, 900);
        page.navigate("http://localhost:" + port + "/");
        assertThat(page.locator("#pane")).isHidden();

        page.locator("#tasks .row .pick").click();
        assertThat(page.locator("#tasks")).isHidden();
        page.locator("#pane .back").click();

        assertThat(page.locator("#tasks")).isVisible();
        assertThat(page.locator("#pane")).isHidden();
      }
    }

    @Test
    void escapeClosesThePaletteButLeavesTheOpenTaskOnNarrowWindow() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      try (Page page = session.newPage()) {
        page.setViewportSize(800, 900);
        page.navigate("http://localhost:" + port + "/");
        page.locator("#tasks .row .pick").click();
        page.keyboard().press("Control+k");
        assertThat(page.locator("#palette")).isVisible();

        page.keyboard().press("Escape");

        assertThat(page.locator("#palette")).isHidden();
        assertThat(page.locator("#pane")).isVisible();
      }
    }
  }
}
