package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Files;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardPickedSettingsTest extends BoardPageContext {

  @Autowired
  BoardPickedSettingsTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void darkThemePickedOnTheGearPaintsAtOnceAndAutoGivesTheSystemThemeBack() {
    openLiveBoard();
    getPage().click("#gear");

    getPage().check("#gear-dialog input[name=theme][value=dark]");
    assertThat(getPage().locator("html")).hasAttribute("data-theme", "dark");
    getPage().check("#gear-dialog input[name=theme][value=auto]");

    assertThat(getPage().locator("html")).not().hasAttribute("data-theme", Pattern.compile(".+"));
  }

  @Test
  void gearClosesOnItsCloseButtonAndOnClickOnItsBackdrop() {
    openLiveBoard();
    getPage().click("#gear");
    getPage().click("#close-gear");
    assertThat(getPage().locator("#gear-dialog")).isHidden();
    getPage().click("#gear");

    getPage().locator("#gear-dialog").dispatchEvent("click");

    assertThat(getPage().locator("#gear-dialog")).isHidden();
  }

  @Test
  void integerAndTextSettingsAreSavedAsNumberAndAsTheTypedText() {
    openLiveBoard();
    getPage()
        .route(
            "**/api/settings",
            route ->
                route.fulfill(
                    new Route.FulfillOptions()
                        .setContentType("application/json")
                        .setBody("{\"message\":\"Changed\",\"restart\":false}")));
    getPage()
        .route(
            "**/api/settings",
            route ->
                route.fulfill(
                    new Route.FulfillOptions()
                        .setContentType("application/json")
                        .setBody(
                            "[{\"setting\":{\"key\":\"tracker.assignee\",\"section\":\"tracker\","
                                + "\"kind\":\"TEXT\",\"options\":[],\"fallback\":null,"
                                + "\"restart\":false},\"value\":null},"
                                + "{\"setting\":{\"key\":\"maxTasks\",\"section\":\"tracker\","
                                + "\"kind\":\"INTEGER\",\"options\":[],\"fallback\":null,"
                                + "\"restart\":false},\"value\":null}]")),
            new Page.RouteOptions().setTimes(1));
    getPage().locator("#gear").click();
    getPage().locator("#gear-settings").click();

    Request number =
        getPage()
            .waitForRequest(
                request -> "PUT".equals(request.method()),
                () -> {
                  getPage().locator("#settings-body [data-key='maxTasks'] input").fill("7");
                  getPage().locator("#settings-body [data-key='maxTasks'] input").blur();
                });
    Request text =
        getPage()
            .waitForRequest(
                request -> "PUT".equals(request.method()),
                () -> {
                  getPage()
                      .locator("#settings-body [data-key='tracker.assignee'] input")
                      .fill("nobody");
                  getPage().locator("#settings-body [data-key='tracker.assignee'] input").blur();
                });

    org.assertj.core.api.Assertions.assertThat(number.postData()).contains("\"value\":7");
    org.assertj.core.api.Assertions.assertThat(text.postData()).contains("\"value\":\"nobody\"");
  }

  @Test
  void boardWhoseCommandsCannotBeReadSaysSo(Page page) {
    page.route(
        "**/api/commands", route -> route.fulfill(new Route.FulfillOptions().setStatus(500)));

    page.navigate("http://localhost:" + getPort() + "/");

    assertThat(page.locator("#toasts .toast.error")).containsText("Cannot read the commands");
  }

  @Test
  void boardPageWithoutFaviconStillTitlesItself(Page page) {
    page.route(
        "**/",
        route -> {
          String body =
              route
                  .fetch()
                  .text()
                  .replaceAll("<link rel=\"icon\"[^>]*type=\"image/svg\\+xml\"[^>]*>", "");
          route.fulfill(new Route.FulfillOptions().setBody(body).setContentType("text/html"));
        });

    page.navigate("http://localhost:" + getPort() + "/");

    assertThat(page).hasTitle("jagt");
  }

  @Test
  void projectPathWithoutSlashOffersNoFoldersAndClearingItClearsTheChecks() throws Exception {
    Files.createDirectories(BoardRootModel.ROOT.resolve("billing/.git"));
    openBoard();
    getPage().locator("#new-task").click();
    getPage().locator("#add-project").click();
    getPage().locator("#project-path").fill(BoardRootModel.ROOT.toString() + "/bill");
    assertThat(getPage().locator("#project-folders option")).hasCount(1);

    getPage().locator("#project-path").fill("bill");
    assertThat(getPage().locator("#project-folders option")).hasCount(0);
    getPage().locator("#project-path").fill("");

    assertThat(getPage().locator("#project-checks")).isEmpty();
  }

  @Test
  void foldersOfferedEarlierAreClearedWhenTheServerRefusesTheNextListing() throws Exception {
    Files.createDirectories(BoardRootModel.ROOT.resolve("billing/.git"));
    openBoard();
    getPage().locator("#new-task").click();
    getPage().locator("#add-project").click();
    getPage().locator("#project-path").fill(BoardRootModel.ROOT + "/bill");
    assertThat(getPage().locator("#project-folders option")).hasCount(1);
    getPage()
        .route(
            Pattern.compile("/api/projects/dirs\\?"),
            route -> route.fulfill(new Route.FulfillOptions().setStatus(500)));

    getPage().locator("#project-path").fill(BoardRootModel.ROOT + "/billi");

    assertThat(getPage().locator("#project-folders option")).hasCount(0);
  }

  @Test
  void projectPathTheServerCannotReadShowsItsRefusalAmongTheChecks() {
    openBoard();
    getPage()
        .route(
            Pattern.compile("/api/projects/check\\?"),
            route -> route.fulfill(new Route.FulfillOptions().setStatus(500)));
    getPage().locator("#new-task").click();
    getPage().locator("#add-project").click();

    getPage().locator("#project-path").fill("nowhere/deeper");

    assertThat(getPage().locator("#project-checks")).not().isEmpty();
  }
}
