package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestPastPollWindowTaskBuilder.pastPollWindow;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.assertions.LocatorAssertions;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardLayoutTest extends BoardPageContext {

  private final List<StatusChange> longHistory =
      Collections.nCopies(
          60, new StatusChange(TaskStatus.IN_PROGRESS, getBreakable().nowMillis() - 60_000, null));

  private final TaskRepo requested = alphaRepo("ABC-1").withMrUrl("https://host.example/mr/7");

  @Autowired
  BoardCardLayoutTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class CardLayoutAndTips {
    @Test
    void cardStaysInsideWindowTooNarrowForItsBadgeAndItsTitleAtOnce() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_FAILED)
                  .repos(List.of(requested))
                  .ticket(tb ->
                      tb.title(
                          "Widget layout is off on every window narrower than a laptop screen"))
                  .build());

      openLiveBoard();
      getPage().setViewportSize(400, 1200);
      getPage().locator("#tasks .row .pick").click();

      assertThat(getPage().locator("article"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void answerRowStaysInViewWhenTheHistoryIsTallerThanThePane() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.history(longHistory))
                  .build());

      openLiveBoard();
      getPage().locator("#tasks .row .pick").click();
      assertThat(getPage().locator("#pane .say input"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
      assertThat(getPage().locator("#pane .say button").first())
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void answerRowStaysInViewWhenTheHistoryIsScrolledToItsTop() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.history(longHistory))
                  .build());

      openLiveBoard();
      getPage().locator("#tasks .row .pick").click();
      getPage()
          .evaluate(
              "document.getElementById('pane').scrollTop = 100000; window.scrollTo(0, 100000)");
      getPage().evaluate("document.getElementById('pane').scrollTop = 0; window.scrollTo(0, 0)");

      assertThat(getPage().locator("#pane .say input"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void titleWithNoPlaceToBreakStillStaysInsideTheCard() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("w".repeat(150)))
                  .build());

      openLiveBoard();
      Object spills =
          getPage()
              .locator("article .title")
              .evaluate("title => title.scrollWidth > title.clientWidth");

      org.assertj.core.api.Assertions.assertThat(spills).isEqualTo(false);
    }

    @Test
    void badgeOpensItsHintFromTheKeyboard() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.REVIEWED).build());
      openLiveBoard();

      getPage().locator("article .badge").focus();

      assertThat(getPage().locator("article .badge")).isFocused();
      assertThat(getPage().locator("#tip")).isVisible();
    }

    @Test
    void keepsLongTipInsideScrollingTipWhichStaysShownUnderThePointer(Page page) {
      getState()
          .putTask(
              "ABC-1",
              pastPollWindow(
                      alphaTask("ABC-1", TaskStatus.CI_POLLING).repos(List.of(requested)),
                      getBreakable().nowMillis())
                  .build());
      page.setViewportSize(1300, 190);
      page.route("**/api/tasks", _ -> {});
      page.route("**/api/tasks", Route::resume, new Page.RouteOptions().setTimes(1));

      page.navigate("http://localhost:" + getPort() + "/");

      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      assertThat(page.locator("article .mr-age")).isVisible();
      page.locator("article .mr-age").focus();
      page.evaluate("() => new Promise(done => requestAnimationFrame(() => done(true)))");

      assertThat(page.locator("#tip")).hasClass("scrolls");

      page.locator("article .mr-age").dispatchEvent("pointerover");
      page.locator("#tip").dispatchEvent("pointerover");

      assertThat(page.locator("#tip")).isVisible();
    }
  }

  @Nested
  class PhoneLayout {
    @Test
    void phoneShowsTheOpenTaskWithItsVerbsAndSayFormAndNoSidewaysScroll(Page page) {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_FAILED)
                  .repos(List.of(requested))
                  .ticket(tb ->
                      tb.title(
                          "Widget layout is off on every window narrower than a laptop screen"))
                  .build());
      page.setViewportSize(390, 844);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      Object listSpills =
          page.evaluate(
              "document.documentElement.scrollWidth > document.documentElement.clientWidth");

      page.locator("#tasks .row .pick").click();
      page.locator("#pane .tabs button[data-tab=session]").click();
      assertThat(page.locator("#pane .terminal-host .xterm")).hasCount(1);
      Object sayFits =
          page.evaluate(
              "document.querySelector('#pane .say').getBoundingClientRect().bottom <= innerHeig"
                  + "ht");
      Object paneSpills =
          page.evaluate(
              "document.documentElement.scrollWidth > document.documentElement.clientWidth");

      Object pastTheEdge =
          page.evaluate(
              "[...document.querySelectorAll('body *')]"
                  + ".filter(e => e.getBoundingClientRect().width >"
                  + " 0 && e.getBoundingClientRect().right > innerWidth + 1 && !e.closest('dial"
                  + "og,"
                  + " .screen, .doc')).map(e => e.tagName + '.' + e.className + '#' + e.id)");

      org.assertj.core.api.Assertions.assertThat(listSpills).isEqualTo(false);
      org.assertj.core.api.Assertions.assertThat(paneSpills).isEqualTo(false);
      org.assertj.core.api.Assertions.assertThat(sayFits).isEqualTo(true);
      org.assertj.core.api.Assertions.assertThat(pastTheEdge).isEqualTo(java.util.List.of());
      org.assertj.core.api.Assertions.assertThat(
              Objects.requireNonNull(page.locator("#pane .tabs button").first().boundingBox())
                  .height)
          .isLessThan(40);
      assertThat(page.locator("#pane article .actions button").first())
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
      assertThat(page.locator("#pane .say input"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
      assertThat(page.locator("#pane .say button").last())
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void phoneShowsTheWholeReportsMenu(Page page) {
      page.setViewportSize(390, 844);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));

      page.locator("#reports-toggle").click();

      assertThat(page.locator("#reports"))
          .isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
    }

    @Test
    void phoneGivesTheNewTaskBaseBranchFieldRoomToType(Page page) {
      page.setViewportSize(390, 844);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));

      page.locator("#new-task").click();

      org.assertj.core.api.Assertions.assertThat(
              Objects.requireNonNull(page.locator("#base-branch").boundingBox()).width)
          .isGreaterThan(200);
    }
  }
}
