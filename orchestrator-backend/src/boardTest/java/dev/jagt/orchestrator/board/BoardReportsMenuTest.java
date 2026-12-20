package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardReportsMenuTest extends BoardPageContext {

  @Autowired
  BoardReportsMenuTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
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
  void theReportsToggleClosesTheMenuItOpened() {
    openLiveBoard();
    getPage().locator("#reports-toggle").click();
    assertThat(getPage().locator("#reports")).isVisible();

    getPage().locator("#reports-toggle").click();

    assertThat(getPage().locator("#reports")).isHidden();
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
}
