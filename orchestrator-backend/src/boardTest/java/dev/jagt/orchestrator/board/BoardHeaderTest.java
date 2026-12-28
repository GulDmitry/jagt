package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardHeaderTest extends BoardPageContext {

  private static final String FETCH = "fetch";

  private final JobScheduler jobs;

  private final Reach reach;

  @Autowired
  BoardHeaderTest(FakeBreakableJob breakable, StateService state, JobScheduler jobs, Reach reach) {
    super(breakable, state);
    this.jobs = jobs;
    this.reach = reach;
  }

  @Nested
  class HeaderReachAndTab {
    @Test
    void saysNothingInTheHeaderAboutJobsWhileNoneHasFailed() {
      openLiveBoard();

      assertThat(getPage().locator("#jobs-pulse")).isHidden();
    }

    @Test
    void saysOnceInTheHeaderThatJagtLostItsReachAndLogsInFromThere() {
      reach.lost(
          new ReachLost(
              "glab",
              "git.example.invalid",
              List.of("glab", "auth", "login", "--hostname", "git.example.invalid"),
              "glab not logged in to git.example.invalid"));
      openBoard();

      assertThat(getPage().locator("#reach-lost"))
          .hasText("glab not logged in to git.example.invalid");
      assertThat(getPage().locator("#reach-lost"))
          .hasAttribute(
              "data-tip", Pattern.compile("fix: glab auth login --hostname git.example.invalid"));
      getPage().locator("#reach-lost").click();
      assertThat(getPage().locator("#report-body"))
          .containsText("fix: glab auth login --hostname git.example.invalid");
      getPage()
          .locator("#report-section button", new Page.LocatorOptions().setHasText("log in"))
          .click();

      verify(getCommandWindows(), timeout(5_000))
          .openCommandWindow(
              any(),
              any(),
              eq("login"),
              eq(List.of("glab", "auth", "login", "--hostname", "git.example.invalid")));
      reach.reached("glab", "git.example.invalid");
    }

    @Test
    void pressingTheLostReachMarkOpensItsFullErrorAsTextThatCopiesWhole() {
      reach.lost(
          new ReachLost(
              "glab",
              "git.example.invalid",
              List.of("glab", "auth", "login", "--hostname", "git.example.invalid"),
              "glab not logged in to git.example.invalid"));
      openBoard();

      getPage().locator("#reach-lost").click();
      getPage().mouse().move(5, 5);
      getPage().mouse().move(300, 300);
      String copied =
          (String)
              getPage()
                  .evaluate(
                      "() => { const body = document.getElementById('report-body');"
                          + " const range = document.createRange(); range.selectNodeContents(body);"
                          + " const selection = getSelection(); selection.removeAllRanges();"
                          + " selection.addRange(range); return selection.toString().trim(); }");

      assertThat(getPage().locator("#report")).isVisible();
      org.assertj.core.api.Assertions.assertThat(copied)
          .isEqualTo(
              """
              glab not logged in to git.example.invalid
              fix: glab auth login --hostname git.example.invalid
              the next read that succeeds clears this\
              """);
      reach.reached("glab", "git.example.invalid");
    }

    @Test
    void reachLostWithNothingToFixOpensItsErrorWithNoLoginAndItsHoverNamesTheNextProbe() {
      reach.lost(
          new ReachLost(
                  "local-model",
                  "model.example.invalid",
                  List.of(),
                  "local-model cannot reach model.example.invalid")
              .withRetryAt(getBreakable().nowMillis() + Duration.ofMinutes(10).toMillis()));
      openBoard();

      assertThat(getPage().locator("#reach-lost"))
          .hasAttribute("data-tip", Pattern.compile("next read to probe: \\d+m"));
      getPage().locator("#reach-lost").click();
      assertThat(getPage().locator("#report-body"))
          .containsText("local-model cannot reach model.example.invalid");
      assertThat(getPage().locator("#report-section button")).hasCount(0);
      reach.reached("local-model", "model.example.invalid");
    }

    @Test
    void keepsTheTabIconCalmWhereTheHumanStoppedTheBoard() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("board-stopped"), Long.toString(getBreakable().nowMillis()));
      openBoard();
      assertThat(getPage().locator("#role-chips button.chip")).isVisible();

      getPage().waitForTimeout(500);

      assertThat(getPage().locator("link[rel=icon][type='image/svg+xml']"))
          .hasAttribute("href", "favicon.svg");

      getPage().locator("#role-chips button.chip").click();

      assertThat(getPage().locator("#role-chips button.chip")).isHidden();
    }

    @Test
    void theTabIconKeepsTheLatestColourWhenAnEarlierIconReadFinishesLast(Page page) {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .build());
      List<Route> iconReads = new java.util.ArrayList<>();
      page.route(
          "**/favicon.svg",
          route -> {
            if (FETCH.equals(route.request().resourceType())) {
              iconReads.add(route);
            } else {
              route.resume();
            }
          });
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page).hasTitle("(1) jagt");
      page.waitForCondition(() -> iconReads.size() == 1);

      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.CI_FAILED).build());
      page.waitForCondition(() -> iconReads.size() == 2);
      iconReads.get(1).resume();
      assertThat(page.locator("link[rel=icon][type='image/svg+xml']"))
          .hasAttribute("href", Pattern.compile("b42318"));
      iconReads.get(0).resume();
      page.waitForTimeout(300);

      assertThat(page.locator("link[rel=icon][type='image/svg+xml']"))
          .hasAttribute("href", Pattern.compile("b42318"));
    }

    @Test
    void theTabIconTakesTheNextColourFromTheIconItAlreadyRead(Page page) {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.PLAN_PENDING)
                  .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                  .build());
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("link[rel=icon][type='image/svg+xml']"))
          .hasAttribute("href", Pattern.compile("^data:image/svg"));

      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.CI_FAILED).build());

      assertThat(page.locator("link[rel=icon][type='image/svg+xml']"))
          .hasAttribute("href", Pattern.compile("b42318"));
    }

    @Test
    void theHoverGoesWhenItsSourceLosesItsText(Page page) {
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("#title")).hasAttribute("data-tip", Pattern.compile(".+"));
      page.locator("#title").dispatchEvent("pointerover");
      assertThat(page.locator("#tip")).isVisible();
      page.locator("#title").evaluate("title => title.removeAttribute('data-tip')");

      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      assertThat(page.locator("#tip")).isHidden();
    }

    @Test
    void givesActBackFromTheHeaderWhereItStoppedItself() throws Exception {
      Files.createDirectories(BoardRootModel.ROOT.resolve("roles/master"));
      Files.writeString(BoardRootModel.ROOT.resolve("roles/master/brief.md"), "brief");
      Files.writeString(BoardRootModel.ROOT.resolve("act-stopped"), "ABC-1\n");
      openBoard();
      assertThat(getPage().locator("#role-chips button.chip")).isVisible();

      getPage().locator("#role-chips button.chip").click();

      assertThat(getPage().locator("#role-chips button.chip")).isHidden();
    }

    @Test
    void theTitleHoverNamesTheRunningVersion() {
      openBoard();

      assertThat(getPage().locator("#title"))
          .hasAttribute("data-tip", Pattern.compile("^jagt \\d+\\.\\d+\\.\\d+"));
    }
  }

  @Nested
  class LostReachCount {
    @Test
    void oneMarkCountsThreeReachesAndDropsTheOneThatReadsGreen() {
      reach.lost(
          new ReachLost("glab", "a.example.invalid", List.of(), "glab token rejected")
              .withProject("alpha")
              .withVariable("EXAMPLE_TOKEN"));
      reach.lost(
          new ReachLost("npm", "b.example.invalid", List.of(), "npm token rejected")
              .withProject("alpha"));
      reach.lost(
          new ReachLost("glab", "c.example.invalid", List.of(), "glab token rejected")
              .withProject("beta"));
      openBoard();

      assertThat(getPage().locator("#reach-lost")).hasCount(1);
      assertThat(getPage().locator("#reach-lost")).hasText("3 lost reaches");
      assertThat(getPage().locator("#reach-lost"))
          .hasAttribute(
              "data-tip",
              Pattern.compile(
                  "alpha · glab · a.example.invalid\\nglab token rejected\\n.*EXAMPLE_TOKEN.*"
                      + "beta · glab · c.example.invalid",
                  Pattern.DOTALL));
      reach.reached("beta", "glab", "c.example.invalid");
      jobs.runNow("breakable");
      assertThat(getPage().locator("#reach-lost")).hasText("2 lost reaches");
      assertThat(getPage().locator("#reach-lost"))
          .not()
          .hasAttribute("data-tip", Pattern.compile("beta"));
      reach.reached("alpha", "glab", "a.example.invalid");
      reach.reached("alpha", "npm", "b.example.invalid");
    }
  }

  @Nested
  class GearSettingsAppearance {
    @Test
    void theDarkThemeChosenOnTheGearSurvivesReload() {
      openBoard();

      getPage().click("#gear");
      getPage().check("#gear-dialog input[name=theme][value=dark]");
      getPage().reload();

      assertThat(getPage().locator("html")).hasAttribute("data-theme", "dark");
    }

    @Test
    void theGearOffersNoLogOutWhileTheBoardSitsBehindNoLogin() {
      openBoard();

      getPage().click("#gear");

      assertThat(getPage().locator("#gear-dialog")).isVisible();
      assertThat(getPage().locator("#gear-logout")).isHidden();
    }

    @Test
    void theGearOpensTheDialogWithAppearanceLanguageAndConfigurationEachUnderItsHeading() {
      openBoard();

      getPage().click("#gear");

      assertThat(getPage().locator("#gear-dialog")).isVisible();
      assertThat(getPage().locator("#gear-dialog h2"))
          .hasText(new String[] {"Appearance", "Language", "Configuration"});
    }

    @Test
    void darkAndPolishChosenOnTheGearReadAsChosenAfterReloadAndShowTheirChoiceChecked() {
      openBoard();
      getPage().click("#gear");
      getPage().check("#gear-dialog input[name=theme][value=dark]");
      getPage().check("#gear-dialog input[name=lang][value=pl]");
      assertThat(getPage().locator("#reports-toggle")).hasText("Raporty ▾");

      getPage().reload();

      assertThat(getPage().locator("html")).hasAttribute("data-theme", "dark");
      assertThat(getPage().locator("html")).hasAttribute("lang", "pl");
      getPage().click("#gear");
      assertThat(getPage().locator("#gear-dialog input[name=theme][value=dark]")).isChecked();
      assertThat(getPage().locator("#gear-dialog input[name=lang][value=pl]")).isChecked();
      assertThat(getPage().locator("#gear-dialog input[name=theme][value=dark]"))
          .hasAttribute("aria-checked", "true");
    }

    @Test
    void escapeClosesTheGearDialogAndFocusReturnsToTheGear() {
      openBoard();
      getPage().click("#gear");
      assertThat(getPage().locator("#gear-dialog")).isVisible();

      getPage().keyboard().press("Escape");

      assertThat(getPage().locator("#gear-dialog")).isHidden();
      assertThat(getPage().locator("#gear")).isFocused();
    }

    @Test
    void polishChosenOnTheGearReadsInPolishAndSurvivesReload() {
      openBoard();

      getPage().click("#gear");
      getPage().check("#gear-dialog input[name=lang][value=pl]");
      assertThat(getPage().locator("#reports-toggle")).hasText("Raporty ▾");
      getPage().reload();

      assertThat(getPage().locator("#reports-toggle")).hasText("Raporty ▾");
      assertThat(getPage().locator("html")).hasAttribute("lang", "pl");
    }

    @Test
    void keyMissingFromTheChosenCatalogShowsEnglish() throws IOException {
      Files.createDirectories(BoardRootModel.ROOT.resolve("i18n"));
      Files.writeString(
          BoardRootModel.ROOT.resolve("i18n/xx.json"),
          "{\"language.name\": \"Testish\", \"reports.toggle\": \"Reports-xx\"}");
      Files.writeString(BoardRootModel.ROOT.resolve("i18n/index.json"), "[\"xx\"]");
      openBoard();

      getPage().click("#gear");
      getPage().check("#gear-dialog input[name=lang][value=xx]");

      assertThat(getPage().locator("#reports-toggle")).hasText("Reports-xx");
      assertThat(getPage().locator("#new-task span")).hasText("New task");
    }

    @Test
    void catalogInTheRootOverridesShippedKeyAndKeepsTheRest() throws IOException {
      Files.createDirectories(BoardRootModel.ROOT.resolve("i18n"));
      Files.writeString(
          BoardRootModel.ROOT.resolve("i18n/pl.json"), "{\"reports.toggle\": \"Zestawienia\"}");
      openBoard();

      getPage().click("#gear");
      getPage().check("#gear-dialog input[name=lang][value=pl]");

      assertThat(getPage().locator("#reports-toggle")).hasText("Zestawienia");
      assertThat(getPage().locator("#new-task span")).hasText("Nowe zadanie");
    }
  }
}
