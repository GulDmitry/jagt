package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardOverflowTest extends BoardPageContext {

  private final TaskRepo requested = alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7");

  @Autowired
  BoardOverflowTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  @Tag("scenario:board-verbs/a-deployed-task-is-open")
  void restartAgentStandsBehindTheOverflowOfDeployedTask() {
    getState()
        .putTask(
            "ABC-1", alphaTask("ABC-1", TaskStatus.DEPLOYED).repos(List.of(requested)).build());

    openLiveBoard();

    assertThat(getPage().locator("article .overflow button[data-action=respawn]")).isHidden();
    assertThat(getPage().locator("article > .actions > button[data-action=respawn]")).hasCount(0);
    getPage().locator("article details.overflow > summary").click();
    assertThat(getPage().locator("article .overflow button[data-action=respawn]")).isVisible();
  }

  @Test
  @Tag("scenario:board-verbs/revert-is-the-highlighted-move")
  void revertStandsOnTheCardNotBehindTheOverflowWhenItIsTheHighlightedMove() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.DEPLOY_CONFLICT)
                .work(wb ->
                    wb.deployment(
                            new Deployment(
                                1,
                                List.of(
                                    Deployment.Target.of("alpha", "dev")
                                        .withMerge("abc1234")
                                        .withConflict(Conflict.of(Deployment.Cause.REVERT, 1))),
                                0,
                                null))
                        .master(Master.defaults().withLeft("revert the conflict")))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article > .actions > button.primary[data-action=revert]"))
        .hasText("Revert");
    assertThat(getPage().locator("article .overflow button[data-action=revert]")).hasCount(0);
  }
}
