package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardWithheldTest extends BoardPageContext {

  @Autowired
  BoardWithheldTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  @Tag("scenario:deploy-on-approval/a-withheld-deploy")
  void cardWearsOneMarkAndItsDeployVerbShowsItWithheldWhileDeployIsWithheld() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.APPROVED)
                .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                .build()
                .withTicket(t -> t.withWithheld("deploy", true))
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

    openLiveBoard();

    assertThat(getPage().locator("article .meta .status")).containsText("⊘");
    assertThat(getPage().locator("article button.withheld")).hasText("Deploy");
  }

  @Test
  void cardWearsNoMarkWhereNothingIsWithheld() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.APPROVED)
                .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7")))
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

    openLiveBoard();

    assertThat(getPage().locator("article .meta .status")).not().containsText("⊘");
  }
}
