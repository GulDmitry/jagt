package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardInteractionLogTest extends BoardPageContext {

  private final JobScheduler jobs;

  @Autowired
  BoardInteractionLogTest(FakeBreakableJob breakable, StateService state, JobScheduler jobs) {
    super(breakable, state);
    this.jobs = jobs;
  }

  @Test
  void pressIsLoggedByItsVerbAndItsTasksStatusAlone() throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.FOCUS, null))
        .thenReturn(new Pressed("Focused ABC-1.", Outcome.Kind.OK));
    openLiveBoard();

    getPage().waitForResponse("**/api/interactions", () -> button(getPage(), "Focus").click());

    org.assertj.core.api.Assertions.assertThat(
            Files.readString(BoardRootModel.ROOT.resolve("records/interactions.jsonl")))
        .contains("\"control\":\"action:focus\",\"status\":\"IN_PROGRESS\"")
        .doesNotContain("ABC-1")
        .doesNotContain("a1");
  }

  @Test
  void pickingRowIsLoggedWithTheRowsStatus() throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();
    assertThat(getPage().locator("#tasks .row")).hasCount(1);

    getPage()
        .waitForResponse(
            "**/api/interactions", () -> getPage().locator("#tasks .row .pick").click());

    org.assertj.core.api.Assertions.assertThat(
            Files.readString(BoardRootModel.ROOT.resolve("records/interactions.jsonl")))
        .contains("\"control\":\"select\",\"status\":\"IN_PROGRESS\"")
        .doesNotContain("ABC-1");
  }

  @Test
  void fiftyPressesAreSentTogetherWithoutWaitingForTheSettleTime() throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();
    assertThat(getPage().locator("#tasks .row")).hasCount(1);

    Response sent =
        getPage()
            .waitForResponse(
                "**/api/interactions",
                () ->
                    getPage()
                        .evaluate(
                            "Array.from({ length: 50 }, () =>"
                                + " document.querySelector('#tasks .row .pick').click())"));

    String body = java.util.Objects.requireNonNull(sent.request().postData());
    org.assertj.core.api.Assertions.assertThat(body.split("\"control\"", -1)).hasSize(51);
  }

  @Test
  void keyIsLoggedByItsLetterAndTheOpenTasksStatus() throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();
    assertThat(getPage().locator("#tasks .row")).hasCount(1);

    getPage().waitForResponse("**/api/interactions", () -> getPage().keyboard().press("j"));

    org.assertj.core.api.Assertions.assertThat(
            Files.readString(BoardRootModel.ROOT.resolve("records/interactions.jsonl")))
        .contains("\"control\":\"key:j\",\"status\":\"IN_PROGRESS\"");
  }

  @Test
  void taskTurningRequiredIsLoggedOnceByItsStatusAloneWhateverBoardsAreOpen(Page second)
      throws Exception {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();
    second.navigate("http://localhost:" + getPort() + "/");
    assertThat(getPage().locator("#tasks .row")).hasCount(1);
    assertThat(second.locator("#tasks .row")).hasCount(1);

    getPage()
        .waitForResponse(
            "**/api/interactions",
            () -> {
              getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.REVIEWED).build());
              getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
            });
    second.waitForResponse("**/api/interactions", () -> second.keyboard().press("j"));

    String log = Files.readString(BoardRootModel.ROOT.resolve("records/interactions.jsonl"));
    org.assertj.core.api.Assertions.assertThat(log)
        .contains("\"control\":\"shown:required\",\"status\":\"REVIEWED\"")
        .doesNotContain("ABC-1")
        .doesNotContain("a1");
    org.assertj.core.api.Assertions.assertThat(log.split("shown:required", -1)).hasSize(2);
  }

  @Test
  void theFailedJobsChipAppearingIsLoggedWithoutStatus() throws Exception {
    getBreakable().breakIt();
    openLiveBoard();

    getPage()
        .waitForResponse(
            "**/api/interactions",
            () -> {
              jobs.runNow("breakable");
              getPage()
                  .waitForCondition(
                      () -> !jobs.summary(getBreakable().nowMillis()).failing().isEmpty());
              getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
            });

    org.assertj.core.api.Assertions.assertThat(
            Files.readString(BoardRootModel.ROOT.resolve("records/interactions.jsonl")))
        .contains("\"control\":\"shown:jobs-failed\",\"status\":null");
  }
}
