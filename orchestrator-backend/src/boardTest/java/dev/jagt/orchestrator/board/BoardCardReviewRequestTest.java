package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestAlphaAndBetaTaskBuilder.alphaAndBetaTask;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardReviewRequestTest extends BoardPageContext {

  private final TaskRepo requested = alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7");

  @Autowired
  BoardCardReviewRequestTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void cardSaysHowLongTheReviewRequestHasBeenOpen() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_POLLING)
                .repos(List.of(requested))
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
            "ABC-1", alphaTask("ABC-1", TaskStatus.CI_POLLING).repos(List.of(requested)).build());

    openLiveBoard();

    assertThat(getPage().locator("article .mr-age")).hasText("request");
  }

  @Test
  void opensTheReviewRequestFromTheAgeItIsWearing() {
    getState()
        .putTask(
            "ABC-1", alphaTask("ABC-1", TaskStatus.CI_POLLING).repos(List.of(requested)).build());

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
                .repos(List.of(requested))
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
                .repos(List.of(requested))
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("running").build()));

    openLiveBoard();

    assertThat(getPage().locator("article .detail")).hasCount(0);
  }
}
