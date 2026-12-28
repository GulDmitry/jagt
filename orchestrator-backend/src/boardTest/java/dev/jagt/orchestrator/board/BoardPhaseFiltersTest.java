package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardPhaseFiltersTest extends BoardPageContext {

  @Autowired
  BoardPhaseFiltersTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class PhaseFilters {
    @Test
    void showsOnlyThePhaseWhoseCountWasClicked() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      getPage().locator("#phases button.phase").nth(1).click();

      assertThat(getPage().locator("article .alias")).hasText(new String[] {"a2"});
    }

    @Test
    void keepsEveryPhaseCountWhileOneOfThemIsTheFilter() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      getPage().locator("#phases button.phase").nth(1).click();

      assertThat(getPage().locator("#phases")).containsText("build 1 · review 1");
    }

    @Test
    void refusesToFilterByPhaseThatHoldsNothing() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(getPage().locator("#phases button.phase").nth(1)).isDisabled();
    }

    @Test
    void saysThatFiltersAreHidingEverythingRatherThanShowingBlankBoard() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .build());

      openLiveBoard();
      getPage().locator("#filter").fill("nothing matches this");

      assertThat(getPage().locator("article")).hasCount(0);
      assertThat(getPage().locator("#filtered"))
          .hasText("No task matches: 1 filter(s) on, 1 task(s) hidden.");
    }

    @Test
    void clearsEveryFilterAtOnce() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      getPage().locator("#phases button.phase").nth(1).click();
      getPage().locator("#phases .clear-filters").click();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a1", "a2"});
    }

    @Test
    void narrowsTheBoardToWhateverMatchesTheTypedText() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Invoice totals are wrong"))
                  .build());

      openLiveBoard();
      getPage().locator("#filter").fill("invoice");

      assertThat(getPage().locator("article .alias")).hasText(new String[] {"a2"});
    }

    @Test
    void findsTaskByItsTicketNumberAsWellAsItsTitle() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState()
          .putTask(
              "XYZ-9",
              TaskStateBuilder.of(
                      "alpha",
                      BoardRootModel.ROOT.resolve("XYZ-9-alpha").toString(),
                      TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("x1"))
                  .build());

      openLiveBoard();
      getPage().locator("#filter").fill("xyz-9");

      assertThat(getPage().locator("article .alias")).hasText(new String[] {"x1"});
    }

    @Test
    void anEmptyBoardSaysWhereTaskComesFrom() {
      openLiveBoard();

      assertThat(getPage().locator("#empty")).containsText("No tasks yet.");
      assertThat(getPage().locator("#empty")).not().containsText("ABC-42");
    }
  }

  @Nested
  class PhaseCountsAndOrder {
    @Test
    void countsEveryPhaseWhetherOrNotItHoldsTask() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());
      getState()
          .putTask(
              "ABC-3",
              TaskStateBuilder.of(
                      "beta",
                      BoardRootModel.ROOT.resolve("ABC-3-beta").toString(),
                      TaskStatus.DEPLOYED)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("b1"))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#phases .phase"))
          .hasText(
              new String[] {"build 1", "review 1", "check 0", "ready 0", "deploy 1", "done 0"});
      assertThat(getPage().locator("#phases"))
          .hasText("build 1 · review 1 · check 0 · ready 0 · deploy 1 · done 0 · order: added");
    }

    @Test
    void thePhaseHoverListsEachStatusWordOfItsRowsOnItsOwnLine() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.DEPLOYED).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.DEPLOY_CONFLICT).build());
      openLiveBoard();

      getPage().locator("#phases button.phase").nth(4).hover();
      String hover = (String) getPage().locator("#tip").evaluate("tip => tip.innerText");

      org.assertj.core.api.Assertions.assertThat(hover)
          .isEqualTo("show only deploy\ncounts: deployed\ncounts: deploy conflict");
    }

    @Test
    void ordersTasksAsTheyWereRegisteredSoReusedAliasCannotMoveCardAlreadyOnTheBoard() {
      getState().putTask("ABC-10", alphaTask("ABC-10", TaskStatus.IN_PROGRESS).build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis() - 60_000))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a10", "a2"});
    }

    @Test
    void ordersTasksByAliasWhenTheOrderControlIsPressed() {
      getState().putTask("ABC-10", alphaTask("ABC-10", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();
      getPage().locator("#phases button.order").click();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a2", "a10"});
      assertThat(getPage().locator("#phases button.order")).hasText("order: alias");
    }

    @Test
    void theHeaderCountsTheTasksWhoseTurnItIs() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEWED).build());

      openLiveBoard();

      assertThat(getPage().locator("#waiting")).hasText("1 need your action");
    }

    @Test
    void pressingTheWaitingCountListsOnlyTheTasksWhoseTurnItIs() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEWED).build());
      openLiveBoard();

      getPage().locator("#waiting").click();

      assertThat(getPage().locator("#filter")).hasValue("is:mine");
      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a2"});
    }
  }
}
