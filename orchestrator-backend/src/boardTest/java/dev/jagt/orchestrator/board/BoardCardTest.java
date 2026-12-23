package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestAlphaAndBetaTaskBuilder.alphaAndBetaTask;
import static dev.jagt.orchestrator.board.TestSharedBranchTaskBuilder.onSharedBranch;
import static dev.jagt.orchestrator.board.TestShipsStoppedTaskBuilder.stoppedOnShips;
import static dev.jagt.orchestrator.board.TestStalledPollTaskBuilder.stalledPollTask;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import dev.jagt.orchestrator.e2e.FakeRefusingProcesses;
import dev.jagt.orchestrator.job.tracker.TicketPrefetchJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardTest extends BoardPageContext {

  private final List<StatusChange> longHistory =
      Collections.nCopies(
          60, new StatusChange(TaskStatus.IN_PROGRESS, getBreakable().nowMillis() - 60_000, null));

  private final TicketPrefetchJob ticketPrefetch;
  private final FakeRefusingProcesses processes;

  @Autowired
  BoardCardTest(
      FakeBreakableJob breakable,
      StateService state,
      TicketPrefetchJob ticketPrefetch,
      FakeRefusingProcesses processes) {
    super(breakable, state);
    this.ticketPrefetch = ticketPrefetch;
    this.processes = processes;
  }

  @Nested
  class ReviewRequestLabels {
    @Test
    void cardSaysHowLongTheReviewRequestHasBeenOpen() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb ->
                      rb.requestOpenedAt(
                          getBreakable().nowMillis() - java.time.Duration.ofHours(8).toMillis()))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .mr-age")).hasText("request 8h");
    }

    @Test
    void offersTheRequestUnagedWhileNoReadHasSaidWhenItWasOpened() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .mr-age")).hasText("request");
    }

    @Test
    void opensTheReviewRequestFromTheAgeItIsWearing() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article a.mr-age"))
          .hasAttribute("href", "https://host.example/mr/7");
    }

    @Test
    void opensTheRequestFromItsProjectsNameWhereTheBoardNamesProjects() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb ->
                      rb.requestOpenedAt(
                          getBreakable().nowMillis() - java.time.Duration.ofHours(8).toMillis()))
                  .build());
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
      openBoard();
      getPage().locator("#tasks .row:has-text(\"a1\")").click();

      assertThat(getPage().locator("#pane article a.mr-age")).hasText("alpha 8h");
    }

    @Test
    void namesEachRequestByProjectAndAgesNoneWhenTaskSpansRepositories() {
      getState()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                  .repos(
                      List.of(
                          new TaskRepo(
                              "alpha",
                              BoardRootModel.ROOT.resolve("ABC-1-alpha").toString(),
                              null,
                              "https://host.example/alpha/mr/7"),
                          new TaskRepo(
                              "beta",
                              BoardRootModel.ROOT.resolve("ABC-1-beta").toString(),
                              null,
                              "https://host.example/beta/mr/3")))
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("a1"))
                  .round(rb ->
                      rb.requestOpenedAt(
                          getBreakable().nowMillis() - java.time.Duration.ofHours(8).toMillis()))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .mr-age")).hasText(new String[] {"alpha", "beta"});
    }

    @Test
    void taskSpanningRepositoriesNamesEachOnceWithItsRequestOnTheName() {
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

      assertThat(getPage().locator("article .meta > *")).hasCount(3);
      assertThat(getPage().locator("article .meta .repos")).hasText("alpha + beta ✓");
    }

    @Test
    void saysNothingUnderCardAboutRequestItAlreadyLinksTo() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("running").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .detail")).hasCount(0);
    }
  }

  @Nested
  class PollAndStatusChip {
    @Test
    void showsTheStatusInWordsWithItsOwnAgeInsideTheSameChip() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .status")).hasText("out for review 0m");
      assertThat(getPage().locator("article .status .age")).hasText("0m");
    }

    @Test
    void pollThatStoppedRingsTheRequestRatherThanTakingFifthPlaceInTheRow() {
      getState()
          .putTask(
              "ABC-1", stalledPollTask(BoardRootModel.ROOT, getBreakable().nowMillis()).build());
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
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb ->
                      rb.mrCreatedAt(
                              getBreakable().nowMillis() - java.time.Duration.ofDays(9).toMillis())
                          .lastPolledAt(getBreakable().nowMillis()))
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
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("!7")))
                  .round(rb ->
                      rb.mrCreatedAt(
                              getBreakable().nowMillis() - java.time.Duration.ofDays(9).toMillis())
                          .lastPolledAt(getBreakable().nowMillis()))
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
      getState()
          .putTask("ABC-1", onSharedBranch(alphaTask("ABC-1", TaskStatus.IN_PROGRESS)).build());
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
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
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
                  .withStatus(TaskStatus.DEPLOY_CONFLICT, "conflict", getBreakable().nowMillis()));

      assertThat(getPage().locator("#tip")).containsText("resolve the conflict");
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

  @Nested
  class TicketAndTaskNumber {
    @Test
    void opensTheTicketFromTheTaskNumber() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article a.id"))
          .hasAttribute("href", "https://tracker.example/ABC-1");
    }

    @Test
    void prefetchingTheTicketOfWorkingTaskStartsNoHostCommand() {
      TaskState linked =
          alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
              .build();
      getState().putTask("ABC-1", linked);

      ticketPrefetch.run("ABC-1", linked);

      org.assertj.core.api.Assertions.assertThat(processes.drainRefused()).isEmpty();
    }

    @Test
    void showsTheTaskNumberAsPlainTextWhenNoTrackerGaveItUrl() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(getPage().locator("article a.id")).hasCount(0);
    }

    @Test
    void showsHandEditedAliasAsTextRatherThanAsMarkup() {
      getState()
          .putTask(
              "ABC-1",
              TaskStateBuilder.of(
                      "alpha",
                      BoardRootModel.ROOT.resolve("ABC-1-alpha").toString(),
                      TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("a1<b>x</b>"))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .alias")).hasText("a1<b>x</b>");
      assertThat(getPage().locator("article .alias b")).hasCount(0);
    }
  }

  @Nested
  class CardVerbsAndMoves {
    @Test
    void answersWhoseMoveItIsOnTheCardThatOffersNoButtonToPress() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .standing(sb -> sb.message("already handled").report(AgentReport.NO_CHANGES))
                  .round(rb ->
                      rb.mrCreatedAt(getBreakable().nowMillis())
                          .lastPolledAt(getBreakable().nowMillis()))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .badge")).hasCount(0);
      assertThat(getPage().locator("article .hint")).hasCount(0);
      assertThat(getPage().locator("article .detail"))
          .hasText("ANSWERED: already handled — the open threads are the reviewer's to close");
    }

    @Test
    void interruptsForBlockedTaskAndOnlyOffersTheNextMoveForOneThatCanWait() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_FAILED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.APPROVED)
                  .repos(List.of(alphaRepo("ABC-2").withMrUrl("https://host.example/mr/8")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("#tasks .row .badge"))
          .hasText(new String[] {"relay the failed checks", "you can deploy it"});
      assertThat(getPage().locator("#waiting")).hasText("1 need your action");
      assertThat(getPage().locator("#tasks .group.yours .alias")).hasText(new String[] {"a1"});
    }

    @Test
    void asksForNothingOnCardWhoseChangeIsAlreadyDeployed() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.DEPLOYED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .badge")).hasCount(0);
      assertThat(getPage().locator("#waiting")).isHidden();
    }

    @Test
    void cardGroupsWhatMovesTheTaskOnAwayFromWhatOnlyLooksAtItAndMarksTheObviousOne() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.APPROVED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .actions button"))
          .hasText(
              new String[] {"Check review", "Deploy", "Pause", "Done", "Focus", "Restart agent"});
      assertThat(getPage().locator("article .actions[data-group=\"flow\"] button"))
          .hasText(new String[] {"Check review", "Deploy", "Pause", "Done"});
      assertThat(getPage().locator("article .actions[data-group=\"tool\"] button"))
          .hasText(new String[] {"Focus", "Restart agent"});
      assertThat(getPage().locator("article .actions button.primary")).hasText("Deploy");
    }

    @Test
    void paneCardPutsTheMovesOnOneRowAndTheLooksOnTheRowBelow() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.APPROVED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      var lastMove =
          Objects.requireNonNull(
              getPage()
                  .locator("#pane article .actions[data-group=\"flow\"] button")
                  .last()
                  .boundingBox());
      var firstLook =
          Objects.requireNonNull(
              getPage()
                  .locator("#pane article .actions[data-group=\"tool\"] button")
                  .first()
                  .boundingBox());
      org.assertj.core.api.Assertions.assertThat(firstLook.y)
          .isGreaterThanOrEqualTo(lastMove.y + lastMove.height);
    }

    @Test
    void theObviousActionKeepsItsLabelReadableEvenWhenItSitsInTheQuietRow() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.REVERTED).build());

      openLiveBoard();

      assertThat(getPage().locator("article .actions[data-group=\"tool\"] button.primary"))
          .hasText("Focus");
      assertThat(getPage().locator("article .actions[data-group=\"tool\"] button.primary"))
          .hasCSS("color", "rgb(255, 255, 255)");
    }

    @Test
    void noVerbIsFilledWhileTheAgentHoldsTheMove() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(getPage().locator("article button[data-action=focus]"))
          .not()
          .hasClass(Pattern.compile("\\bprimary\\b"));
    }

    @Test
    void doneStaysMutedAtTheRowsEndEvenWhereItIsTheMove() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.APPROVED).build());

      openLiveBoard();

      assertThat(getPage().locator("article button.apart"))
          .not()
          .hasClass(Pattern.compile("\\bprimary\\b"));
    }

    @Test
    void hoveringTheRevertButtonShowsThatItTakesOnlyTheLastDeployBackOut() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.DEPLOYED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build());

      openLiveBoard();
      button(getPage(), "Revert").hover();

      assertThat(getPage().locator("#tip")).isVisible();
      assertThat(getPage().locator("#tip"))
          .hasText("revert the last deploy's merge commit and push; earlier deploys stay live");
    }
  }

  @Nested
  class CardLayoutAndTips {
    @Test
    void cardStaysInsideWindowTooNarrowForItsBadgeAndItsTitleAtOnce() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_FAILED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .ticket(tb ->
                      tb.title(
                          "Widget layout is off on every window narrower than a laptop screen"))
                  .build());

      openLiveBoard();
      getPage().setViewportSize(400, 1200);
      getPage().locator("#tasks .row .pick").click();

      assertThat(getPage().locator("article"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void answerRowStaysInViewWhenTheHistoryIsTallerThanThePane() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.history(longHistory))
                  .build());

      openLiveBoard();
      getPage().locator("#tasks .row .pick").click();
      assertThat(getPage().locator("#pane .say input"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
      assertThat(getPage().locator("#pane .say button").first())
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void answerRowStaysInViewWhenTheHistoryIsScrolledToItsTop() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.history(longHistory))
                  .build());

      openLiveBoard();
      getPage().locator("#tasks .row .pick").click();
      getPage()
          .evaluate(
              "document.getElementById('pane').scrollTop = 100000; window.scrollTo(0, 100000)");
      getPage().evaluate("document.getElementById('pane').scrollTop = 0; window.scrollTo(0, 0)");

      assertThat(getPage().locator("#pane .say input"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void titleWithNoPlaceToBreakStillStaysInsideTheCard() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("w".repeat(150)))
                  .build());

      openLiveBoard();
      Object spills =
          getPage()
              .locator("article .title")
              .evaluate("title => title.scrollWidth > title.clientWidth");

      org.assertj.core.api.Assertions.assertThat(spills).isEqualTo(false);
    }

    @Test
    void badgeOpensItsHintFromTheKeyboard() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.REVIEWED).build());
      openLiveBoard();

      getPage().locator("article .badge").focus();

      assertThat(getPage().locator("article .badge")).isFocused();
      assertThat(getPage().locator("#tip")).isVisible();
    }

    @Test
    void keepsLongTipInsideScrollingTipWhichStaysShownUnderThePointer(Page page) {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .round(rb ->
                      rb.mrCreatedAt(
                              getBreakable().nowMillis() - java.time.Duration.ofDays(9).toMillis())
                          .lastPolledAt(getBreakable().nowMillis()))
                  .build());
      page.setViewportSize(1300, 190);

      page.navigate("http://localhost:" + getPort() + "/");

      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      assertThat(page.locator("article .mr-age")).isVisible();
      page.locator("article .mr-age").focus();

      assertThat(page.locator("#tip")).hasClass("scrolls");

      page.locator("article .mr-age").dispatchEvent("pointerover");
      page.locator("#tip").dispatchEvent("pointerover");

      assertThat(page.locator("#tip")).isVisible();
    }
  }

  @Nested
  class PhoneLayout {
    @Test
    void phoneShowsTheOpenTaskWithItsVerbsAndSayFormAndNoSidewaysScroll(Page page) {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_FAILED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .ticket(tb ->
                      tb.title(
                          "Widget layout is off on every window narrower than a laptop screen"))
                  .build());
      page.setViewportSize(390, 844);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      Object listSpills =
          page.evaluate(
              "document.documentElement.scrollWidth > document.documentElement.clientWidth");

      page.locator("#tasks .row .pick").click();
      page.locator("#pane .tabs button[data-tab=session]").click();
      assertThat(page.locator("#pane .terminal-host .xterm")).hasCount(1);
      Object sayFits =
          page.evaluate(
              "document.querySelector('#pane .say').getBoundingClientRect().bottom <= innerHeig"
                  + "ht");
      Object paneSpills =
          page.evaluate(
              "document.documentElement.scrollWidth > document.documentElement.clientWidth");

      Object pastTheEdge =
          page.evaluate(
              "[...document.querySelectorAll('body *')]"
                  + ".filter(e => e.getBoundingClientRect().width >"
                  + " 0 && e.getBoundingClientRect().right > innerWidth + 1 && !e.closest('dial"
                  + "og,"
                  + " .screen, .doc')).map(e => e.tagName + '.' + e.className + '#' + e.id)");

      org.assertj.core.api.Assertions.assertThat(listSpills).isEqualTo(false);
      org.assertj.core.api.Assertions.assertThat(paneSpills).isEqualTo(false);
      org.assertj.core.api.Assertions.assertThat(sayFits).isEqualTo(true);
      org.assertj.core.api.Assertions.assertThat(pastTheEdge).isEqualTo(java.util.List.of());
      org.assertj.core.api.Assertions.assertThat(
              Objects.requireNonNull(page.locator("#pane .tabs button").first().boundingBox())
                  .height)
          .isLessThan(40);
      assertThat(page.locator("#pane article .actions button").first())
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
      assertThat(page.locator("#pane .say input"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
      assertThat(page.locator("#pane .say button").last())
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void phoneShowsTheWholeReportsMenu(Page page) {
      page.setViewportSize(390, 844);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));

      page.locator("#reports-toggle").click();

      assertThat(page.locator("#reports"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void phoneGivesTheNewTaskBaseBranchFieldRoomToType(Page page) {
      page.setViewportSize(390, 844);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));

      page.locator("#new-task").click();

      org.assertj.core.api.Assertions.assertThat(
              Objects.requireNonNull(page.locator("#base-branch").boundingBox()).width)
          .isGreaterThan(200);
    }
  }

  @Nested
  class DeployVerbColour {
    @Test
    void theDeployVerbIsColouredWhileItsLastRunIsStillLive() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.DEPLOYED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .work(wb ->
                      wb.deployment(
                          new Deployment(
                              1,
                              List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")),
                              1,
                              null)))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article button.again")).hasText("Deploy");
      assertThat(getPage().locator("article .meta .status.live")).hasCount(0);
    }

    @Test
    void theDeployVerbKeepsItsFillAndTakesTheMarkAsRingWhileItIsTheHighlightedMove() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.APPROVED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .work(wb ->
                      wb.deployment(
                          new Deployment(
                              1,
                              List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")),
                              1,
                              null)))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article button.primary.again")).hasText("Deploy");
    }

    @Test
    void theStateSaysTheWorkIsLiveWhereNoVerbOnTheCardIsTheDeploy() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .work(wb ->
                      wb.deployment(
                          new Deployment(
                              1,
                              List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")),
                              1,
                              null)))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article button.again")).hasCount(0);
      assertThat(getPage().locator("article .meta .status.live")).hasCount(1);
    }

    @Test
    void theDeployVerbIsPlainWhileNothingOfTheTaskIsLive() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.APPROVED)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article button[data-action=deploy]")).isVisible();
      assertThat(getPage().locator("article button.again")).hasCount(0);
    }
  }

  @Nested
  class SessionJudgementHover {
    @Test
    void cardsHoverSaysWhatTheSessionJudgedOnEachSwitch() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .gate(gb -> gb.switches(java.util.Map.of("visualize", "no — config-only change")))
                  .build());
      openBoard();

      assertThat(getPage().locator("article .title"))
          .hasAttribute("data-tip", "visualize: no — config-only change");
    }

    @Test
    void stoppedCardAsksToLiftTheStopWithItsReasonAndHoldsTheEvidenceInTheSameHover() {
      getState()
          .putTask(
              "ABC-42",
              stoppedOnShips(
                      alphaTask("ABC-42", TaskStatus.CI_POLLING)
                          .repos(
                              List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                          .ticket(tb -> tb.alias("a1")))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("article .badge"))
          .hasText("lift the stop — ships with no new note");
      assertThat(getPage().locator("article .badge"))
          .hasAttribute(
              "data-tip",
              Pattern.compile(
                  "a ship asked past 3 without a new note\\n"
                      + "Check a new note or commit waits to ship; if one does, report a jagt"
                      + " defect\\n"
                      + "stopped 14 Nov 2023, 22:13 UTC"));
    }

    @Test
    void triagedStopCarriesItsReadAsTheLastLineOfTheHover() {
      TaskStop stop =
          new TaskStop(
                  TaskStop.Trigger.SHIPS,
                  1_700_000_000_000L,
                  "a ship asked past 3 without a new note")
              .withRead(
                  new StopTriage(
                      StopTriage.Who.JAGT,
                      "ships counted past a merge",
                      "H",
                      StopTriage.Lift.SAFE,
                      "request merged",
                      ""));
      getState()
          .putTask(
              "ABC-42",
              alphaTask("ABC-42", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                  .ticket(tb -> tb.alias("a1"))
                  .work(wb -> wb.stop(stop))
                  .build());

      openBoard();

      assertThat(getPage().locator("article .badge"))
          .hasAttribute(
              "data-tip",
              Pattern.compile(
                  "stopped 14 Nov 2023, 22:13 UTC\\n"
                      + "triage reads: jagt — ships counted past a merge \\(H\\), lift looks"
                      + " safe"));
    }
  }
}
