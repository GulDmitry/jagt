package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardIdleInputTest extends BoardPageContext {

  @Autowired
  BoardIdleInputTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void escapeWithNothingElseOpenLeavesTheOpenTaskOnNarrowWindow(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    page.setViewportSize(800, 900);
    page.navigate("http://localhost:" + getPort() + "/");
    page.locator("#tasks .row .pick").click();
    assertThat(page.locator("#pane")).isVisible();

    page.keyboard().press("Escape");

    assertThat(page.locator("#pane")).isHidden();
    assertThat(page.locator("#tasks")).isVisible();
  }

  @Test
  void clickInsideReportOutsideEveryTaskLinkLeavesTheReportOpen() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-stats").click();
    assertThat(getPage().locator("#report")).isVisible();

    getPage().locator("#report-body").dispatchEvent("click");

    assertThat(getPage().locator("#report")).isVisible();
  }

  @Test
  void clickOnTheReportsMenuBesideItsButtonsKeepsTheMenuOpen() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();

    getPage().locator("#reports").dispatchEvent("click");

    assertThat(getPage().locator("#reports")).isVisible();
  }

  @Test
  void pressingAnywhereOutsideTheOpenReportsMenuClosesIt() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    assertThat(getPage().locator("#reports")).isVisible();

    getPage().locator("#filter").click();

    assertThat(getPage().locator("#reports")).isHidden();
  }

  @Test
  void clickOnTheSeparatorBetweenPhasesFiltersNothing() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openLiveBoard();

    getPage().locator("#phases .sep").first().dispatchEvent("click");

    assertThat(getPage().locator("#phases button[aria-pressed=true]")).hasCount(0);
  }

  @Test
  void clickBesideTheRunButtonOfTheJobsTableRunsNothing() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();

    getPage().locator("table.jobs").first().dispatchEvent("click");

    assertThat(getPage().locator("#toasts .toast")).hasCount(0);
  }

  @Test
  void jobRunTheServerRefusesIsToastedAsAnError() {
    openLiveBoard();
    getPage()
        .route(
            Pattern.compile("/api/commands/run\\?about=breakable$"),
            route ->
                route.fulfill(
                    new Route.FulfillOptions()
                        .setStatus(409)
                        .setContentType("application/json")
                        .setBody("{\"message\":\"already running\"}")));
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();

    getPage().locator("table.jobs button[data-job=breakable]").click();

    assertThat(getPage().locator("#toasts .toast.error")).isVisible();
  }

  @Test
  void taskWithoutAliasIsNamedByDashOnTheRowAndTheCard() {
    getState()
        .putTask(
            "ABC-7",
            TaskStateBuilder.of(
                    "alpha",
                    BoardRootModel.ROOT.resolve("ABC-7-alpha").toString(),
                    TaskStatus.IN_PROGRESS)
                .build());

    openLiveBoard();

    assertThat(getPage().locator("#tasks .row .alias")).hasText("-");
    assertThat(getPage().locator("#pane article .alias")).hasText("-");
  }
}
