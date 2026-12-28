package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestPastPollWindowTaskBuilder.pastPollWindow;
import static dev.jagt.orchestrator.board.TestSharedBranchTaskBuilder.onSharedBranch;
import static dev.jagt.orchestrator.board.TestStalledPollTaskBuilder.stalledPollTask;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardStatusChipTest extends BoardPageContext {

  private final TaskRepo requested = alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7");

  @Autowired
  BoardCardStatusChipTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void showsTheStatusInWordsWithItsOwnAgeInsideTheSameChip() {
    getState()
        .putTask(
            "ABC-1", alphaTask("ABC-1", TaskStatus.CI_POLLING).repos(List.of(requested)).build());

    openLiveBoard();

    assertThat(getPage().locator("article .status")).hasText("out for review 0m");
    assertThat(getPage().locator("article .status .age")).hasText("0m");
  }

  @Test
  void pollThatStoppedRingsTheRequestRatherThanTakingFifthPlaceInTheRow() {
    getState()
        .putTask("ABC-1", stalledPollTask(BoardRootModel.ROOT, getBreakable().nowMillis()).build());
    getState()
        .putTask(
            "ABC-2",
            TaskStateBuilder.of(
                    "beta",
                    BoardRootModel.ROOT.resolve("ABC-2-beta").toString(),
                    TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                .ticket(tb -> tb.alias("b2"))
                .build());

    openLiveBoard();

    Locator meta =
        getPage().locator("article", new Page.LocatorOptions().setHasText("a1")).locator(".meta");
    assertThat(meta.locator("a.mr-age.stalled")).hasCount(1);
    assertThat(meta.locator("> *")).hasCount(3);
  }

  @Test
  void requestNothingPollsAnyMoreSaysWhyInItsHover() {
    getState()
        .putTask(
            "ABC-1",
            pastPollWindow(
                    alphaTask("ABC-1", TaskStatus.CI_POLLING).repos(List.of(requested)),
                    getBreakable().nowMillis())
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article a.mr-age.stalled"))
        .hasAttribute(
            "data-tip",
            Pattern.compile(
                "polling stopped — no further polls: this round is past its 24h window"));
  }

  @Test
  void pollThatStoppedOnRequestWithNoLinkRingsTheStatus() {
    getState()
        .putTask(
            "ABC-1",
            pastPollWindow(
                    alphaTask("ABC-1", TaskStatus.CI_POLLING)
                        .repos(List.of(alphaRepo("ABC-1").withMrUrl("!7"))),
                    getBreakable().nowMillis())
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article .status.stalled"))
        .hasAttribute(
            "data-tip",
            Pattern.compile(
                "polling stopped — no further polls: this round is past its 24h window"));
  }

  @Test
  void statusChipCarriesNoHistoryInItsHover() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openLiveBoard();

    assertThat(getPage().locator("article .status"))
        .not()
        .hasAttribute("data-tip", Pattern.compile("IN_PROGRESS|_"));
  }

  @Test
  void liveStatusOpensItsHoverFromTheKeyboard() {
    getState().putTask("ABC-1", onSharedBranch(alphaTask("ABC-1", TaskStatus.IN_PROGRESS)).build());
    openLiveBoard();
    getPage().locator("article .status").focus();

    assertThat(getPage().locator("#tip")).containsText("its work is on a shared branch");
  }

  @Test
  void tipBeingReadStaysOpenInItsNewWordsWhenRepaintRebuildsItsCard() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.APPROVED)
                .repos(List.of(requested))
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));
    openLiveBoard();
    getPage().locator("article .badge").focus();
    assertThat(getPage().locator("#tip")).containsText("approved: deploy or done");

    getState()
        .putTask(
            "ABC-1",
            getState()
                .task("ABC-1")
                .orElseThrow()
                .withStatus(TaskStatus.REVERTED, "reverted", getBreakable().nowMillis()));

    assertThat(getPage().locator("#tip"))
        .containsText("the deploy was reverted: ship a fix, or done to close");
  }

  @Test
  void tooltipGoesAwayWithThePointerThatOpenedIt() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

    openLiveBoard();
    button(getPage(), "Focus").hover();
    getPage().locator("#phases").hover();

    assertThat(getPage().locator("#tip")).isHidden();
  }
}
