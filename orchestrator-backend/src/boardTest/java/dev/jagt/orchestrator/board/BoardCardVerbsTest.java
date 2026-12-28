package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestShipsStoppedTaskBuilder.stoppedOnShips;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardVerbsTest extends BoardPageContext {

  private final TaskRepo requested = alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7");

  @Autowired
  BoardCardVerbsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class CardVerbsAndMoves {
    @Test
    void answersWhoseMoveItIsOnTheCardThatOffersNoButtonToPress() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
                  .repos(List.of(requested))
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
              stoppedOnShips(alphaTask("ABC-1", TaskStatus.CI_POLLING).repos(List.of(requested)))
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
          .hasText(new String[] {"lift the stop — ships with no new note", "you can deploy it"});
      assertThat(getPage().locator("#waiting")).hasText("1 need your action");
      assertThat(getPage().locator("#tasks .group.project .alias"))
          .hasText(new String[] {"a1", "a2"});
    }

    @Test
    void asksForNothingOnCardWhoseChangeIsAlreadyDeployed() {
      getState()
          .putTask(
              "ABC-1", alphaTask("ABC-1", TaskStatus.DEPLOYED).repos(List.of(requested)).build());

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
                  .repos(List.of(requested))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article .actions button"))
          .hasText(
              new String[] {
                "Deploy", "Check review", "Pause", "Done", "Focus", "Shelve", "Restart agent"
              });
      assertThat(getPage().locator("article .actions[data-group=\"flow\"] button"))
          .hasText(new String[] {"Deploy", "Check review", "Pause", "Done"});
      assertThat(getPage().locator("article .actions[data-group=\"tool\"] button"))
          .hasText(new String[] {"Focus", "Shelve", "Restart agent"});
      assertThat(getPage().locator("article .actions button.primary")).hasText("Deploy");
    }

    @Test
    void paneCardPutsTheMovesOnOneRowAndTheLooksOnTheRowBelow() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.APPROVED)
                  .repos(List.of(requested))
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
              "ABC-1", alphaTask("ABC-1", TaskStatus.DEPLOYED).repos(List.of(requested)).build());

      openLiveBoard();
      getPage().locator("article details.overflow > summary").click();
      button(getPage(), "Revert").hover();

      assertThat(getPage().locator("#tip")).isVisible();
      assertThat(getPage().locator("#tip"))
          .hasText("revert the last deploy's merge commit and push; earlier deploys stay live");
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
                  .repos(List.of(requested))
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
                  .repos(List.of(requested))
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
                  .repos(List.of(requested))
                  .build()
                  .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

      openLiveBoard();

      assertThat(getPage().locator("article button[data-action=deploy]")).isVisible();
      assertThat(getPage().locator("article button.again")).hasCount(0);
    }
  }
}
