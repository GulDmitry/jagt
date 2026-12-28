package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardStopKindsTest extends BoardPageContext {

  @Autowired
  BoardStopKindsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void pausedCardSaysYouPausedItWithItsOwnMarkAndNeverJagtStopped() {
    getState()
        .putTask(
            "ABC-42",
            alphaTask("ABC-42", TaskStatus.IN_PROGRESS)
                .work(wb ->
                    wb.stop(
                        new TaskStop(TaskStop.Trigger.PAUSE, 1_700_000_000_000L, "you paused it")))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article .badge.optional.paused"))
        .hasText("you can lift the pause");
    assertThat(getPage().locator("article .badge"))
        .hasAttribute("data-tip", Pattern.compile("you paused this task; lift your pause"));
    assertThat(getPage().locator("article .status.paused")).containsText("‖ paused");
    assertThat(getPage().locator("article .status.stalled")).hasCount(0);
    assertThat(getPage().locator("article")).not().containsText(Pattern.compile("jagt stopped"));
    assertThat(getPage().locator("#waiting")).isHidden();
  }

  @Test
  void jagtStoppedCardAsksToLiftTheStopWithTheStopMarkAndItsRing() {
    TaskStop stop =
        new TaskStop(
            TaskStop.Trigger.SHIPS, 1_700_000_000_000L, "a ship asked past 3 without a new note");
    getState()
        .putTask(
            "ABC-42",
            alphaTask("ABC-42", TaskStatus.CI_POLLING)
                .repos(List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                .work(wb -> wb.stop(stop).master(Master.defaults().withAskedStop(stop.key())))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article .badge.required.stop"))
        .hasText("lift the stop — ships with no new note");
    assertThat(getPage().locator("article .mr-age.stalled")).hasCount(1);
  }

  @Test
  void brokenStopWearsTheProblemMarkWithoutTheRing() {
    getState()
        .putTask(
            "ABC-42",
            alphaTask("ABC-42", TaskStatus.CI_POLLING)
                .repos(List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                .work(wb ->
                    wb.stop(
                        new TaskStop(
                            TaskStop.Trigger.CHECKS, 1_700_000_000_000L, "no pipeline read")))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article .badge.problem")).hasCount(1);
    assertThat(getPage().locator("article .badge.stop")).hasCount(0);
    assertThat(getPage().locator("article .mr-age.stalled")).hasCount(0);
  }

  @Test
  void brokenStopAndPlanWaitingForYouWearDifferentMarksEachWithItsLegendRow() {
    getState()
        .putTask(
            "ABC-42",
            alphaTask("ABC-42", TaskStatus.CI_POLLING)
                .repos(List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                .work(wb ->
                    wb.stop(
                        new TaskStop(
                            TaskStop.Trigger.CHECKS, 1_700_000_000_000L, "no pipeline read")))
                .build());
    getState()
        .putTask(
            "ABC-43",
            alphaTask("ABC-43", TaskStatus.PLAN_PENDING)
                .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                .build());

    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-help").click();

    assertThat(getPage().locator("#tasks button[data-select='ABC-42'] .badge.problem")).hasCount(1);
    assertThat(getPage().locator("#tasks button[data-select='ABC-43'] .badge.problem")).hasCount(0);
    assertThat(getPage().locator("#tasks button[data-select='ABC-43'] .badge.required"))
        .hasCount(1);
    assertThat(getPage().locator("#report-section .legend .badge.problem")).hasCount(1);
    assertThat(getPage().locator("#report-section .legend .badge.required.stop")).hasCount(1);
    assertThat(getPage().locator("#report-section .legend .badge.optional.paused")).hasCount(1);
    assertThat(getPage().locator("#report-section .legend .status.paused")).hasCount(1);
  }
}
