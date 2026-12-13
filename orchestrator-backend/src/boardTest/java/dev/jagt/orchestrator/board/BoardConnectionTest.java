package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.AriaRole;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardConnectionTest extends BoardPageContext {

  @Autowired
  BoardConnectionTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class PageLoadAndReconnect {
    @Test
    void pageThatOutlivedRestartLoadsTheNewBoardWhenItReconnects(Page page) {
      page.route(
          "**/api/events",
          route ->
              route.fulfill(
                  new com.microsoft.playwright.Route.FulfillOptions()
                      .setContentType("text/event-stream")
                      .setBody("event:open\ndata:second\n\n")));
      page.route(
          "**/api/events",
          route ->
              route.fulfill(
                  new com.microsoft.playwright.Route.FulfillOptions()
                      .setContentType("text/event-stream")
                      .setBody("event:open\ndata:first\n\n")),
          new Page.RouteOptions().setTimes(1));
      page.navigate("http://localhost:" + getPort() + "/");

      var reload = page.waitForRequest("http://localhost:" + getPort() + "/", () -> {});

      org.assertj.core.api.Assertions.assertThat(reload.isNavigationRequest()).isTrue();
    }

    @Test
    void pageThatOutlivedRestartDoesNotReloadWhileAFormIsOpen(Page page) {
      page.clock().install();
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-5");
      page.route(
          "**/api/events",
          route ->
              route.fulfill(
                  new Route.FulfillOptions()
                      .setContentType("text/event-stream")
                      .setBody("event:open\ndata:another-run\n\n")));
      List<String> loads = new java.util.concurrent.CopyOnWriteArrayList<>();
      page.onRequest(request -> {
        if (request.isNavigationRequest()) {
          loads.add(request.url());
        }
      });

      page.clock().runFor(50_500);
      page.waitForRequest("**/api/events", () -> page.clock().runFor(1_000));

      org.assertj.core.api.Assertions.assertThat(loads).isEmpty();
      assertThat(page.locator("#ref")).hasValue("ABC-5");
    }

    @Test
    void theManifestTheBoardPageLinksIsServedAsManifest() {
      openBoard();
      String href = (String) getPage().locator("link[rel=manifest]").evaluate("link => link.href");

      APIResponse manifest = getSession().request().get(Objects.requireNonNull(href));

      org.assertj.core.api.Assertions.assertThat(href)
          .isEqualTo("http://localhost:" + getPort() + "/manifest.webmanifest");
      org.assertj.core.api.Assertions.assertThat(manifest.status()).isEqualTo(200);
      org.assertj.core.api.Assertions.assertThat(manifest.headers().get("content-type"))
          .startsWith("application/manifest+json");
    }

    @Test
    void pageReadsTheBoardAndItsVerbsOnceWhenItOpens() {
      List<String> reads = new java.util.concurrent.CopyOnWriteArrayList<>();
      getSession().onRequest(request -> reads.add(request.url().replaceFirst("^http://[^/]+", "")));

      openLiveBoard();
      assertThat(getPage().locator("#show-help")).hasCount(1);

      org.assertj.core.api.Assertions.assertThat(reads).filteredOn("/api/tasks"::equals).hasSize(1);
      org.assertj.core.api.Assertions.assertThat(reads)
          .filteredOn("/api/commands"::equals)
          .hasSize(1);
    }

    @Test
    void pageThatOutlivedRestartKeepsAnOpenFormUntilItCloses(Page page) {
      page.clock().install();
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-5");
      page.route(
          "**/api/events",
          route ->
              route.fulfill(
                  new Route.FulfillOptions()
                      .setContentType("text/event-stream")
                      .setBody("event:open\ndata:another-run\n\n")));
      List<String> loads = new java.util.concurrent.CopyOnWriteArrayList<>();
      page.onRequest(request -> {
        if (request.isNavigationRequest()) {
          loads.add(request.url());
        }
      });

      page.clock().runFor(50_500);
      page.waitForRequest("**/api/events", () -> page.clock().runFor(1_000));
      page.waitForTimeout(500);

      org.assertj.core.api.Assertions.assertThat(loads).isEmpty();
      assertThat(page.locator("#ref")).hasValue("ABC-5");
      page.waitForRequest(
          "http://localhost:" + getPort() + "/", () -> page.keyboard().press("Escape"));
    }
  }

  @Nested
  class StaleAndReconnect {
    @Test
    void boardCutOffFromTheBackendSaysItIsStaleAndOffersNothingUntilItReconnects(Page page) {
      page.route("**/api/events", Route::abort);
      page.navigate("http://localhost:" + getPort() + "/");

      assertThat(page.locator("#offline")).isVisible();
      assertThat(page.locator("#board")).hasAttribute("inert", "");

      page.unroute("**/api/events");

      assertThat(page.locator("#offline"))
          .isHidden(new LocatorAssertions.IsHiddenOptions().setTimeout(10_000));
      assertThat(page.locator("#board")).not().hasAttribute("inert", "");
    }

    @Test
    void boardWhosePushConnectionFellSilentSaysItIsStaleAndConnectsAgain(Page page) {
      page.clock().install();
      page.addInitScript(
          "const listen = EventSource.prototype.addEventListener;"
              + " EventSource.prototype.addEventListener = function (name, handler, options) {"
              + " if (name === 'beat') {"
              + " listen.call(this, name, () => {"
              + " document.documentElement.dataset.beaten = 'yes'; }); }"
              + " return listen.call(this, name, handler, options); };");
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("html")).hasAttribute("data-beaten", "yes");

      page.clock().runFor(50_500);
      assertThat(page.locator("#offline")).isVisible();
      page.waitForRequest("**/api/events", () -> page.clock().runFor(1_000));

      assertThat(page.locator("#offline")).isHidden();
    }

    @Test
    void boardWhosePushConnectionNeverAnswersConnectsAgain(Page page) {
      page.clock().install();
      page.route("**/api/events", _ -> {});
      page.waitForRequest(
          "**/api/events", () -> page.navigate("http://localhost:" + getPort() + "/"));
      page.clock().runFor(50_500);
      assertThat(page.locator("#offline")).isVisible();
      page.unroute("**/api/events");

      page.waitForRequest("**/api/events", () -> page.clock().runFor(1_000));

      assertThat(page.locator("#offline")).isHidden();
    }

    @Test
    void boardWhosePushConnectionWasRefusedTriesAgainOnItsOwn(Page page) {
      page.route(
          "**/api/events", route -> route.fulfill(new Route.FulfillOptions().setStatus(403)));
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("#offline")).isVisible();

      page.unroute("**/api/events");

      assertThat(page.locator("#offline"))
          .isHidden(new LocatorAssertions.IsHiddenOptions().setTimeout(10_000));
    }
  }

  @Nested
  class RepaintAndFocus {
    @Test
    void stateChangeRepaintsAnOpenBoardWithNobodyReloadingIt() {
      openLiveBoard();

      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      assertThat(getPage().locator("article .alias")).hasText("a1");
    }

    @Test
    void anOlderReadArrivingLastDoesNotPaintOverNewerOne() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      List<Route> held = new java.util.concurrent.CopyOnWriteArrayList<>();
      List<APIResponse> read = new java.util.concurrent.CopyOnWriteArrayList<>();
      getPage()
          .route(
              "**/api/tasks",
              route -> {
                read.add(route.fetch());
                held.add(route);
              });
      getPage()
          .waitForRequest(
              "**/api/tasks",
              () ->
                  getState()
                      .putTask(
                          "ABC-1",
                          getState()
                              .task("ABC-1")
                              .orElseThrow()
                              .withStatus(
                                  TaskStatus.REVIEW_PENDING, "older", System.currentTimeMillis())));
      getPage().waitForCondition(() -> held.size() == 1);
      getPage()
          .waitForRequest(
              "**/api/tasks",
              () ->
                  getState()
                      .putTask(
                          "ABC-1",
                          getState()
                              .task("ABC-1")
                              .orElseThrow()
                              .withStatus(
                                  TaskStatus.CI_POLLING, "newer", System.currentTimeMillis())));
      getPage().waitForCondition(() -> held.size() == 2);
      held.get(1).fulfill(new Route.FulfillOptions().setResponse(read.get(1)));
      assertThat(getPage().locator("article .status")).containsText("out for review");

      getPage()
          .waitForRequestFinished(
              () -> held.get(0).fulfill(new Route.FulfillOptions().setResponse(read.get(0))));
      getPage()
          .evaluate(
              "() => new Promise(done =>"
                  + " setTimeout(() => requestAnimationFrame(() => done(true))))");

      org.assertj.core.api.Assertions.assertThat(getPage().locator("article .status").textContent())
          .contains("out for review");
    }

    @Test
    void repaintLeavesKeyboardFocusOnTheButtonItWasOn() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());
      openLiveBoard();
      Locator focus =
          getPage()
              .locator("article", new Page.LocatorOptions().setHasText("a1"))
              .getByRole(
                  AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Focus").setExact(true));
      focus.focus();

      getState()
          .putTask(
              "ABC-2",
              getState()
                  .task("ABC-2")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "done", System.currentTimeMillis()));

      assertThat(getPage().locator("#tasks .row .status"))
          .containsText(new String[] {"agent working", "review"});
      assertThat(focus).isFocused();
    }

    @Test
    void buttonPressedFromTheKeyboardKeepsTheFocusOnceItsMoveHasRun() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      when(getCommands().press("ABC-1", TaskAction.FOCUS, null))
          .thenReturn(new Pressed("Focused ABC-1.", Outcome.Kind.OK));

      openLiveBoard();
      Locator focus = button(getPage(), "Focus");
      focus.focus();
      focus.press("Enter");

      assertThat(getPage().locator("#toasts .toast")).hasText("Focused ABC-1.");
      assertThat(focus).isFocused();
    }

    @Test
    void repaintLeavesKeyboardFocusOnTheChipOfTheCardItRebuilt() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .work(wb ->
                      wb.deployment(
                          new Deployment(
                              1,
                              List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")),
                              1,
                              null)))
                  .build());
      openLiveBoard();
      getPage().locator("article .status").focus();

      getState()
          .putTask(
              "ABC-1",
              getState()
                  .task("ABC-1")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "done", System.currentTimeMillis()));

      assertThat(getPage().locator("article .status")).containsText("review");
      assertThat(getPage().locator("article .status")).isFocused();
    }

    @Test
    void repaintKeepsTheTipOfChipWhoseCardDidNotChange() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .work(wb ->
                      wb.deployment(
                          new Deployment(
                              1,
                              List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")),
                              1,
                              null)))
                  .build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .work(wb ->
                      wb.deployment(
                          new Deployment(
                              1,
                              List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")),
                              1,
                              null)))
                  .build());
      openLiveBoard();
      getPage()
          .locator("article", new Page.LocatorOptions().setHasText("a1"))
          .locator(".status")
          .focus();
      assertThat(getPage().locator("#tip")).containsText("shared branch");

      getState()
          .putTask(
              "ABC-2",
              getState()
                  .task("ABC-2")
                  .orElseThrow()
                  .withStatus(TaskStatus.REVIEW_PENDING, "done", System.currentTimeMillis()));

      assertThat(getPage().locator("#tasks .row .status"))
          .containsText(new String[] {"agent working", "review"});
      assertThat(getPage().locator("#tip")).isVisible();
    }
  }
}
