package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class BoardJobsTableTest extends BoardPageContext {

  private final JobScheduler jobs;
  private final BoardStop boardStop;

  @Autowired
  BoardJobsTableTest(
      FakeBreakableJob breakable, StateService state, JobScheduler jobs, BoardStop boardStop) {
    super(breakable, state);
    this.jobs = jobs;
    this.boardStop = boardStop;
  }

  @Test
  void theReportsMenuOpensReportAndClosesOnEscape() {
    openLiveBoard();

    getPage().locator("#reports-toggle").click();
    assertThat(getPage().locator("#reports")).isVisible();
    getPage().keyboard().press("Escape");
    assertThat(getPage().locator("#reports")).isHidden();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-stats").click();

    assertThat(getPage().locator("#report")).isVisible();
    assertThat(getPage().locator("#reports")).isHidden();
  }

  @Test
  void failedJobOpensFromTheHeaderAsTableWhoseRowRunsItNow() {
    getBreakable().breakIt();
    openLiveBoard();
    jobs.runNow("breakable");
    getPage().waitForCondition(getBreakable()::failing);
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

    getPage().locator("#jobs-pulse").click();
    assertThat(getPage().locator("table.jobs tr:has(button[data-job=breakable])"))
        .hasClass(Pattern.compile("failed"));
    getPage().locator("table.jobs button[data-job=breakable]").click();

    assertThat(getPage().locator("#toasts .toast").last())
        .containsText("breakable runs within a second");
  }

  @Test
  void theReportsToggleClosesTheMenuItOpened() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    assertThat(getPage().locator("#reports")).isVisible();

    getPage().locator("#reports-toggle").click();

    assertThat(getPage().locator("#reports")).isHidden();
  }

  @ParameterizedTest
  @CsvSource({"null,next run: -$", "1000,next run: due$"})
  void theFailedJobsChipNamesWhenTheNextRunComes(String nextRunAt, String tip, Page page) {
    page.route(
        "**/api/tasks",
        route -> {
          var real = route.fetch();
          var jobs = "\"jobs\":{\"count\":1,\"nextRunAt\":" + nextRunAt + ",\"failing\":[\"x\"]}";
          var body = real.text().replaceFirst("\"jobs\":\\{[^}]*\\}", jobs);
          route.fulfill(new Route.FulfillOptions().setResponse(real).setBody(body));
        });

    page.navigate("http://localhost:" + getPort() + "/");

    assertThat(page.locator("#jobs-pulse")).hasAttribute("data-tip", Pattern.compile(tip));
  }

  @Test
  void theReportsMenuOpensTheJobsTableWithRunButtonWhileNoJobFails() {
    openLiveBoard();

    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();

    assertThat(getPage().locator("#jobs-pulse")).isHidden();
    assertThat(getPage().locator("table.jobs button[data-job=breakable]")).isVisible();
  }

  @Test
  void aSlowJobRunFromTheTableShowsRunningAndItsRowRepaintsWhenTheRunEnds() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();
    getPage().waitForCondition(getBreakable()::idleAfterRunning);
    CountDownLatch release = new CountDownLatch(1);
    getBreakable().holdRunsOn(release);
    Locator row = getPage().locator("table.jobs tr:has(button[data-job=breakable])");
    try {
      row.locator("button[data-job=breakable]").click();

      assertThat(row.locator("td").nth(3)).hasText("running now");
      release.countDown();
      assertThat(row.locator("td").nth(3)).hasText(Pattern.compile("^[01]s ago$"));
      assertThat(row.locator("button[data-job=breakable]")).isEnabled();
    } finally {
      release.countDown();
    }
  }

  @Test
  void pressingRunWhileTheBoardIsStoppedSaysSo() {
    boardStop.engage();
    try {
      openLiveBoard();
      getPage().locator("#reports-toggle").click();
      getPage().locator("#show-jobs").click();

      getPage().locator("table.jobs button[data-job=breakable]").click();

      assertThat(getPage().locator("#toasts .toast").last()).containsText("the board is stopped");
    } finally {
      boardStop.lift();
    }
  }

  @Test
  void theReportsMenuDropsBelowItsButtonAndLeavesTheHeaderOneLine() {
    openLiveBoard();

    getPage().locator("#reports-toggle").click();

    var toggle = getPage().locator("#reports-toggle").boundingBox();
    org.assertj.core.api.Assertions.assertThat(
            Objects.requireNonNull(getPage().locator("#reports").boundingBox()).y)
        .isGreaterThanOrEqualTo(Objects.requireNonNull(toggle).y + toggle.height);
    org.assertj.core.api.Assertions.assertThat(
            Objects.requireNonNull(getPage().locator("body > header").boundingBox()).height)
        .isLessThan(60);
  }

  @Test
  void jobThatHasNotRunYetIsNotCalledFine(Page page) {

    page.navigate("http://localhost:" + getPort() + "/styleguide.html");

    assertThat(page.locator("[data-theme=light] table.jobs [aria-label='not run yet']"))
        .hasCount(1);
  }

  @Test
  void theJobsTableTurnsFailedJobRedWithoutReopeningTheReport() {
    getBreakable().breakIt();
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    getPage().locator("#show-jobs").click();
    Locator row = getPage().locator("table.jobs tr:has(button[data-job=breakable])");
    assertThat(row).not().hasClass(Pattern.compile("failed"));

    jobs.runNow("breakable");
    getPage().waitForCondition(getBreakable()::failing);
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

    assertThat(row).hasClass(Pattern.compile("failed"));
  }

  @Test
  void theJobGroupsOfTheJobsTableShareOneColumnGrid(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");

    var first = page.locator("table.jobs").nth(0);
    var second = page.locator("table.jobs").nth(1);

    org.assertj.core.api.Assertions.assertThat(
            Objects.requireNonNull(first.locator("th").nth(3).boundingBox()).x)
        .isEqualTo(Objects.requireNonNull(second.locator("th").nth(3).boundingBox()).x);
    org.assertj.core.api.Assertions.assertThat(
            Objects.requireNonNull(first.locator("td").nth(3).boundingBox()).x)
        .isEqualTo(Objects.requireNonNull(second.locator("td").nth(3).boundingBox()).x);
    org.assertj.core.api.Assertions.assertThat(first.locator("td").nth(3).boundingBox().width)
        .isEqualTo(second.locator("td").nth(3).boundingBox().width);
  }
}
