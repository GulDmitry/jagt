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
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardHeaderAndFiltersTest extends BoardPageContext {

  private static final String FETCH = "fetch";

  private final JobScheduler jobs;

  private final Reach reach;

  @Autowired
  BoardHeaderAndFiltersTest(
      FakeBreakableJob breakable, StateService state, JobScheduler jobs, Reach reach) {
    super(breakable, state);
    this.jobs = jobs;
    this.reach = reach;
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

  @Nested
  class RequestAndPollText {
    @Test
    void pollRunningAsItShouldIsNotNewsWhileItsNextLookStaysOnTheRequest() {
      long shipped = getBreakable().nowMillis();
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(
                      List.of(
                          alphaRepo("ABC-1").withMrUrl("https://host/alpha/-/merge_requests/1")))
                  .standing(sb -> sb.lastActiveAt(shipped))
                  .round(rb -> rb.mrCreatedAt(shipped).lastPolledAt(shipped))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#auto-review")).isHidden();
      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("next poll 10m"));
    }

    @Test
    void theRequestSaysHowOftenItsTaskWasShipped() {
      long now = getBreakable().nowMillis();
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(
                      List.of(
                          alphaRepo("ABC-1").withMrUrl("https://host/alpha/-/merge_requests/1")))
                  .standing(sb ->
                      sb.lastActiveAt(now)
                          .history(
                              List.of(
                                  new StatusChange(TaskStatus.SHIPPING, now - 3000, null),
                                  new StatusChange(TaskStatus.IN_PROGRESS, now - 2000, null),
                                  new StatusChange(TaskStatus.SHIPPING, now - 1000, null))))
                  .round(rb -> rb.mrCreatedAt(now))
                  .build());

      openBoard();

      assertThat(getPage().locator("article .meta a.mr-age"))
          .hasAttribute("data-tip", Pattern.compile("shipped 2 times"));
    }

    @Test
    void saysNothingAboutPollForTaskThatIsNotOutForReview() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(getPage().locator("article")).hasCount(1);
      assertThat(getPage().locator("article a.mr-age")).hasCount(0);
    }
  }

  @Nested
  class PhaseCountsAndOrder {
    @Test
    void countsEveryPhaseWhetherOrNotItHoldsTask() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());
      getState()
          .putTask(
              "ABC-3",
              TaskStateBuilder.of(
                      "beta",
                      BoardRootModel.ROOT.resolve("ABC-3-beta").toString(),
                      TaskStatus.DEPLOYED)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("b1"))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#phases .phase"))
          .hasText(
              new String[] {"build 1", "review 1", "check 0", "ready 0", "deploy 1", "done 0"});
      assertThat(getPage().locator("#phases"))
          .hasText("build 1 · review 1 · check 0 · ready 0 · deploy 1 · done 0 · order: added");
    }

    @Test
    void thePhaseHoverListsEachStatusWordOfItsRowsOnItsOwnLine() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.DEPLOYED).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.DEPLOY_CONFLICT).build());
      openLiveBoard();

      getPage().locator("#phases button.phase").nth(4).hover();
      String hover = (String) getPage().locator("#tip").evaluate("tip => tip.innerText");

      org.assertj.core.api.Assertions.assertThat(hover)
          .isEqualTo("show only deploy\ncounts: deployed\ncounts: deploy conflict");
    }

    @Test
    void ordersTasksAsTheyWereRegisteredSoReusedAliasCannotMoveCardAlreadyOnTheBoard() {
      getState().putTask("ABC-10", alphaTask("ABC-10", TaskStatus.IN_PROGRESS).build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis() - 60_000))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a10", "a2"});
    }

    @Test
    void ordersTasksByAliasWhenTheOrderControlIsPressed() {
      getState().putTask("ABC-10", alphaTask("ABC-10", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();
      getPage().locator("#phases button.order").click();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a2", "a10"});
      assertThat(getPage().locator("#phases button.order")).hasText("order: alias");
    }

    @Test
    void theHeaderCountsTheTasksWhoseTurnItIs() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEWED).build());

      openLiveBoard();

      assertThat(getPage().locator("#waiting")).hasText("1 need your action");
    }

    @Test
    void pressingTheWaitingCountListsOnlyTheTasksWhoseTurnItIs() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEWED).build());
      openLiveBoard();

      getPage().locator("#waiting").click();

      assertThat(getPage().locator("#filter")).hasValue("is:mine");
      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a2"});
    }
  }

  @Nested
  class RowTitleFit {
    @Test
    void theOpenTaskShowsTitleTooLongForItsRowWhole() {
      String whole = "A ticket whose first paragraph was pasted into its title".repeat(4);
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS).ticket(tb -> tb.title(whole)).build());

      openLiveBoard();

      assertThat(getPage().locator("#pane article .title")).hasText(whole);
      assertThat(getPage().locator("#tasks .row-title")).hasText(whole);
    }

    @Test
    void rowTitleTooLongForItsRowShowsWholeOnHover() {
      String whole = "A ticket whose first paragraph was pasted into its title".repeat(4);
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS).ticket(tb -> tb.title(whole)).build());
      openBoard();

      getPage().locator("#tasks .row-title").hover();

      assertThat(getPage().locator("#tip")).hasText(whole);
    }

    @Test
    void rowBadgeEndsInEllipsisBeforeRowTitleDoes() {
      TaskStop stop =
          new TaskStop(
              TaskStop.Trigger.SHIPS, 1_700_000_000_000L, "a ship asked past 3 without a new note");
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Refund webhook retries"))
                  .work(wb -> wb.stop(stop).master(Master.defaults().withAskedStop(stop.key())))
                  .build());
      openBoard();

      Object badgeClipped =
          getPage()
              .locator("#tasks .row-line .badge")
              .evaluate("e => e.scrollWidth > e.clientWidth");
      Object titleClipped =
          getPage().locator("#tasks .row-title").evaluate("e => e.scrollWidth > e.clientWidth");

      org.assertj.core.api.Assertions.assertThat(badgeClipped).isEqualTo(true);
      org.assertj.core.api.Assertions.assertThat(titleClipped).isEqualTo(false);
    }

    @Test
    void rowTitleThatFitsItsRowShowsNoHover() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS).ticket(tb -> tb.title("Short")).build());
      openBoard();

      getPage().locator("#tasks .row-title").hover();

      assertThat(getPage().locator("#tip")).isHidden();
    }

    @Test
    void theOpenTaskShowsItsWholeLine() {
      String reason = "a merge conflict in a file whose path runs on ".repeat(4);
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.DEPLOY_CONFLICT)
                  .standing(sb -> sb.message(reason))
                  .build());

      openLiveBoard();

      assertThat(getPage().locator("#pane article .detail")).hasText("NEEDS YOU: " + reason);
    }
  }

  @Nested
  class PhaseFilters {
    @Test
    void showsOnlyThePhaseWhoseCountWasClicked() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      getPage().locator("#phases button.phase").nth(1).click();

      assertThat(getPage().locator("article .alias")).hasText(new String[] {"a2"});
    }

    @Test
    void keepsEveryPhaseCountWhileOneOfThemIsTheFilter() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      getPage().locator("#phases button.phase").nth(1).click();

      assertThat(getPage().locator("#phases")).containsText("build 1 · review 1");
    }

    @Test
    void refusesToFilterByPhaseThatHoldsNothing() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();

      assertThat(getPage().locator("#phases button.phase").nth(1)).isDisabled();
    }

    @Test
    void saysThatFiltersAreHidingEverythingRatherThanShowingBlankBoard() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .build());

      openLiveBoard();
      getPage().locator("#filter").fill("nothing matches this");

      assertThat(getPage().locator("article")).hasCount(0);
      assertThat(getPage().locator("#filtered"))
          .hasText("No task matches: 1 filter(s) on, 1 task(s) hidden.");
    }

    @Test
    void clearsEveryFilterAtOnce() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState().putTask("ABC-2", alphaTask("ABC-2", TaskStatus.REVIEW_PENDING).build());

      openLiveBoard();
      getPage().locator("#phases button.phase").nth(1).click();
      getPage().locator("#phases .clear-filters").click();

      assertThat(getPage().locator("#tasks .row .alias")).hasText(new String[] {"a1", "a2"});
    }

    @Test
    void narrowsTheBoardToWhateverMatchesTheTypedText() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Widget layout is off"))
                  .build());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .ticket(tb -> tb.title("Invoice totals are wrong"))
                  .build());

      openLiveBoard();
      getPage().locator("#filter").fill("invoice");

      assertThat(getPage().locator("article .alias")).hasText(new String[] {"a2"});
    }

    @Test
    void findsTaskByItsTicketNumberAsWellAsItsTitle() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      getState()
          .putTask(
              "XYZ-9",
              TaskStateBuilder.of(
                      "alpha",
                      BoardRootModel.ROOT.resolve("XYZ-9-alpha").toString(),
                      TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                  .ticket(tb -> tb.alias("x1"))
                  .build());

      openLiveBoard();
      getPage().locator("#filter").fill("xyz-9");

      assertThat(getPage().locator("article .alias")).hasText(new String[] {"x1"});
    }

    @Test
    void anEmptyBoardSaysWhereTaskComesFrom() {
      openLiveBoard();

      assertThat(getPage().locator("#empty")).containsText("No tasks yet.");
      assertThat(getPage().locator("#empty")).not().containsText("ABC-42");
    }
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
  class ChipDrawing {
    @Test
    void drawsTheBoardTheHumanStoppedAsDashedPausedChip() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("board-stopped"), Long.toString(getBreakable().nowMillis()));

      openBoard();

      assertThat(getPage().locator("#role-chips button.chip.paused")).hasText("‖ board stopped");
    }

    @Test
    void drawsActJagtDroppedAsStalledChip() throws Exception {
      Files.createDirectories(BoardRootModel.ROOT.resolve("roles/master"));
      Files.writeString(BoardRootModel.ROOT.resolve("roles/master/brief.md"), "brief");
      Files.writeString(BoardRootModel.ROOT.resolve("act-stopped"), "ABC-1\n");

      openBoard();

      assertThat(getPage().locator("#role-chips button.chip.stalled")).hasText("■ act stopped");
    }

    @Test
    void drawsStartCutShortAsBadChip() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("pending-starts.json"),
          "[{\"key\":\"ABC-42\",\"request\":{\"ref\":\"ABC-42\"},\"startedAt\":1000,"
              + "\"placement\":\"PLACED\"}]");

      openBoard();

      assertThat(getPage().locator("#role-chips button.chip.bad")).hasText("start interrupted");
    }

    @Test
    void pressingTheStartCutShortChipOpensItsDetailAsTextThatCopiesWhole() throws Exception {
      Files.writeString(
          BoardRootModel.ROOT.resolve("pending-starts.json"),
          "[{\"key\":\"ABC-42\",\"request\":{\"ref\":\"ABC-42\"},\"startedAt\":1000,"
              + "\"placement\":\"PLACED\"}]");
      openBoard();

      getPage().locator("#role-chips .chip.bad").click();
      getPage().mouse().move(5, 5);
      getPage().mouse().move(300, 300);
      getPage().locator("#report-body").selectText();
      String copied = (String) getPage().evaluate("() => getSelection().toString()");

      assertThat(getPage().locator("#report")).isVisible();
      org.assertj.core.api.Assertions.assertThat(copied).contains("ABC-42: ABC-42");
    }

    @Test
    void anOpenTipOnTheJobsChipFollowsItsCountdownThroughRepaint(Page page) {
      getBreakable().breakIt();
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      jobs.runNow("breakable");
      page.waitForCondition(() -> !jobs.summary(getBreakable().nowMillis()).failing().isEmpty());
      page.waitForCondition(() ->
          Objects.requireNonNull(jobs.summary(getBreakable().nowMillis()).nextRunAt())
              > getBreakable().nowMillis());
      long now = getBreakable().nowMillis();
      long nextRunAt = Objects.requireNonNull(jobs.summary(now).nextRunAt());
      getPages().setClockTime(nextRunAt - Duration.ofMinutes(11).toMillis());
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(now))
                  .build());
      page.locator("#jobs-pulse").hover();
      assertThat(page.locator("#tip")).containsText("next run: 11m");

      getPages().setClockTime(nextRunAt - Duration.ofMinutes(6).toMillis());
      getState()
          .putTask(
              "ABC-2",
              alphaTask("ABC-2", TaskStatus.IN_PROGRESS)
                  .standing(sb -> sb.lastActiveAt(now))
                  .build());

      assertThat(page.locator("#tasks .row")).hasCount(2);
      assertThat(page.locator("#tip")).containsText("next run: 6m");
    }

    @Test
    void theJobsChipHoverNamesTheFailingJobAndItsCause() {
      getBreakable().breakIt();
      openBoard();
      jobs.runNow("breakable");
      getPage()
          .waitForCondition(() -> !jobs.summary(getBreakable().nowMillis()).failing().isEmpty());
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      getPage().locator("#jobs-pulse").hover();

      assertThat(getPage().locator("#tip"))
          .containsText("breakable: java.lang.IllegalStateException: job broken");
    }
  }
}
