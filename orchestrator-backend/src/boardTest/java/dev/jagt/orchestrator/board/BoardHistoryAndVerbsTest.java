package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardHistoryAndVerbsTest extends BoardPageContext {

  @Autowired
  BoardHistoryAndVerbsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void verbsKeyRunsItOnTheOpenTask() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.FOCUS, null))
        .thenReturn(new Pressed("Focused ABC-1.", Outcome.Kind.OK));
    openBoard();
    assertThat(getPage().locator("#pane article .alias")).hasText("a1");

    getPage().keyboard().press("f");

    assertThat(getPage().locator("#toasts .toast")).hasText("Focused ABC-1.");
    verify(getCommands()).press("ABC-1", TaskAction.FOCUS, null);
  }

  @Test
  void doneStandsLastInItsRowApartFromTheVerbsThatMoveTheTaskOn() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();

    assertThat(getPage().locator("#pane .actions[data-group=\"flow\"] button").last())
        .hasClass(Pattern.compile("\\bapart\\b"));
    assertThat(getPage().locator("#pane .actions[data-group=\"flow\"] button.apart"))
        .hasText("Done");
    org.assertj.core.api.Assertions.assertThat(
            Objects.requireNonNull(getPage().locator("#pane button.apart").boundingBox()).x)
        .isGreaterThan(
            Objects.requireNonNull(
                    getPage().locator("#pane button[data-action=focus]").boundingBox())
                .x);
  }

  @Test
  void theHeaderSaysWhileTheMasterPressesTheHumansButtons(Page page) {
    page.route(
        "**/api/tasks",
        route ->
            route.fulfill(
                new com.microsoft.playwright.Route.FulfillOptions()
                    .setResponse(route.fetch())
                    .setBody(
                        route
                            .fetch()
                            .text()
                            .replaceFirst(
                                "\"chips\":\\[\\]",
                                "\"chips\":[{\"key\":\"header.acting\",\"broken\":false}]"))));

    page.navigate("http://localhost:" + getPort() + "/");

    assertThat(page.locator("#role-chips .chip")).hasText("Master: act");
  }

  @Test
  void verbsKeyDoesNothingWhileNarrowWindowShowsOnlyTheList(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.FOCUS, null))
        .thenReturn(new Pressed("Focused ABC-1.", Outcome.Kind.OK));
    page.setViewportSize(800, 900);
    page.navigate("http://localhost:" + getPort() + "/");
    assertThat(page.locator("#tasks .row")).hasCount(1);

    page.keyboard().press("f");
    page.keyboard().press("Enter");
    page.keyboard().press("f");

    assertThat(page.locator("#toasts .toast")).hasCount(1);
    verify(getCommands(), org.mockito.Mockito.times(1)).press("ABC-1", TaskAction.FOCUS, null);
  }

  @Test
  void taskWhoseChecksFailedIsTheSessionsTurnWhereTheMasterActsAndItsHistoryReadsInWords() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_FAILED)
                .standing(sb -> sb.message("lint red"))
                .build());
    openBoard();

    assertThat(getPage().locator("#tasks .row .badge.problem")).hasCount(0);
    assertThat(getPage().locator("#pane .history")).containsText("checks failed");
  }

  @Test
  void historyNamesTheCheckerRoleOfAnAcceptanceRound() {
    long now = getBreakable().nowMillis();
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_FAILED)
                .standing(sb ->
                    sb.lastActiveAt(now)
                        .history(
                            List.of(
                                new StatusChange(
                                    TaskStatus.IN_PROGRESS,
                                    now - 60_000,
                                    ActionOrigin.ACCEPTANCE,
                                    null,
                                    null,
                                    "security"))))
                .build());
    openBoard();

    assertThat(getPage().locator("#pane .history li .muted").first()).hasText("security");
  }

  @Test
  void theStatusHistoryReadsNewestFirst() {
    long now = getBreakable().nowMillis();
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_FAILED)
                .standing(sb ->
                    sb.lastActiveAt(now)
                        .history(
                            List.of(
                                new StatusChange(TaskStatus.IN_PROGRESS, now - 3_600_000, null),
                                new StatusChange(TaskStatus.CI_FAILED, now - 60_000, null))))
                .build());
    openBoard();

    assertThat(getPage().locator("#pane .history li").first()).containsText("checks failed");
  }

  @Test
  void aRepeatedRunShowsOnceWithItsCountAndUnfoldsToEveryStep() {
    long now = getBreakable().nowMillis();
    List<StatusChange> history =
        List.of(
            new StatusChange(TaskStatus.PLAN_PENDING, now - 1_000_000, null),
            new StatusChange(TaskStatus.IN_PROGRESS, now - 900_000, null),
            new StatusChange(TaskStatus.CI_FAILED, now - 800_000, null),
            new StatusChange(TaskStatus.REVIEW_PENDING, now - 700_000, null),
            new StatusChange(TaskStatus.IN_PROGRESS, now - 600_000, null),
            new StatusChange(TaskStatus.CI_FAILED, now - 500_000, null),
            new StatusChange(TaskStatus.REVIEW_PENDING, now - 400_000, null),
            new StatusChange(TaskStatus.IN_PROGRESS, now - 300_000, null),
            new StatusChange(TaskStatus.CI_FAILED, now - 200_000, null),
            new StatusChange(TaskStatus.REVIEW_PENDING, now - 100_000, null));
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.CI_FAILED)
                .standing(sb -> sb.lastActiveAt(now).history(history))
                .build());
    openBoard();

    assertThat(getPage().locator("#pane .history ol").first().locator("> li")).hasCount(2);
    assertThat(getPage().locator("#pane .history summary")).containsText("×3");
    assertThat(getPage().locator("#pane .history details li").first()).not().isVisible();

    getPage().locator("#pane .history summary").click();

    assertThat(getPage().locator("#pane .history details li")).hasCount(9);
    assertThat(getPage().locator("#pane .history details li").first()).isVisible();
  }

  @Test
  void stepsReasonReadsInItsHoverAndNowhereOnThePage() {
    long now = getBreakable().nowMillis();
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.REVIEW_PENDING)
                .standing(sb ->
                    sb.lastActiveAt(now)
                        .history(
                            List.of(
                                new StatusChange(TaskStatus.REVIEW_PENDING, now - 60_000, null)
                                    .because("work done, tests green, ready for review"))))
                .build());
    openBoard();

    getPage().locator("#pane .history li").first().hover();

    assertThat(getPage().locator("#tip")).hasText("work done, tests green, ready for review");
    assertThat(getPage().locator("#board")).not().containsText("ready for review");
  }

  @Test
  void theListSaysWhatItsKeysDo() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();

    assertThat(getPage().locator("#tasks .keys")).containsText("n next yours");
  }
}
