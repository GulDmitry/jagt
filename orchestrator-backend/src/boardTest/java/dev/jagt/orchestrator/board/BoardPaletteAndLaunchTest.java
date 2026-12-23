package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.RequestOptions;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class BoardPaletteAndLaunchTest extends BoardPageContext {

  @Autowired
  BoardPaletteAndLaunchTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class PaletteCommands {
    @ParameterizedTest
    @CsvSource({"Macintosh; Intel Mac OS X 10_15_7, ⌘K", "X11; Linux x86_64, Ctrl+K"})
    void thePaletteButtonNamesTheModifierOfTheHumansPlatform(String platform, String label) {
      getSession()
          .addInitScript(
              "Object.defineProperty(navigator, 'userAgent', {get: () => 'Mozilla/5.0 ("
                  + platform
                  + ")'})");

      openBoard();

      assertThat(getPage().locator("#open-palette")).hasText(label);
    }

    @Test
    void thePaletteConfirmsLineItCanRunAsTyped() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();
      getPage().keyboard().press("Control+k");
      getPage().locator("#ask").fill("ship a1");

      assertThat(getPage().locator("#palette-state")).containsText("runs as typed");
    }

    @Test
    void thePaletteExecutesCommandItUnderstandsWithoutPayingForTheModel() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      when(getCommands().press("ABC-1", TaskAction.SHIP, null))
          .thenReturn(new Pressed("Shipped ABC-1 — review request updated.", Outcome.Kind.OK));

      openLiveBoard();
      ask(getPage(), "ship a1");

      assertThat(getPage().locator("#toasts .toast"))
          .hasText("Shipped ABC-1 — review request updated.");
      verifyNoInteractions(getNaturalLanguage());
    }

    @Test
    void thePaletteSendsTheProjectTypedAfterTheTicketToTheVerbThatTakesOne() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      when(getCommands().press("ABC-1", TaskAction.ADD_REPO, "beta"))
          .thenReturn(new Pressed("Added beta to ABC-1.", Outcome.Kind.OK));

      openLiveBoard();
      ask(getPage(), "add-repo ABC-1 beta");

      assertThat(getPage().locator("#toasts .toast")).hasText("Added beta to ABC-1.");
      verify(getCommands()).press("ABC-1", TaskAction.ADD_REPO, "beta");
    }

    @Test
    void thePaletteSaysSoBeforeRunningWhenItCannotFindTheTask() {
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();
      getPage().keyboard().press("Control+k");
      getPage().locator("#ask").fill("ship nope");

      assertThat(getPage().locator("#palette-state")).hasClass(Pattern.compile("\\bbad\\b"));
      assertThat(getPage().locator("#palette-state")).containsText("no task");
    }

    @Test
    void thePaletteJudgesLineTypedBeforeTheCommandsArrivedOnceTheyDo(Page page) {
      List<Route> verbs = new ArrayList<>();
      page.route("**/api/commands", verbs::add);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      page.keyboard().press("Control+k");
      page.locator("#ask").fill("ship nope");

      verbs.get(0).resume();

      assertThat(page.locator("#palette-state")).hasClass(Pattern.compile("\\bbad\\b"));
    }

    @Test
    void commandSentBeforeTheCommandsArrivedRunsOnceTheyDoWithoutPayingTheModel(Page page) {
      when(getLauncher().launchLine(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));
      List<Route> verbs = new ArrayList<>();
      page.route("**/api/commands", verbs::add);
      page.navigate("http://localhost:" + getPort() + "/");
      assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
      ask(page, "do ABC-9 plan keep the API stable");

      verbs.get(0).resume();

      assertThat(page.locator("#toasts .toast")).containsText("Started ABC-9.");
      verifyNoInteractions(getNaturalLanguage());
    }

    @Test
    void thePaletteRunsRetiredVerbItselfInsteadOfPayingTheModelForIt() {
      getState()
          .putTask(
              "ABC-1",
              alphaTask("ABC-1", TaskStatus.CI_POLLING)
                  .repos(List.of(alphaRepo("ABC-1").withMrUrl("https://host/x/merge_requests/7")))
                  .build());
      when(getCommands().press("ABC-1", TaskAction.SWEEP, null))
          .thenReturn(new Pressed("sweep ABC-1: checks success", Outcome.Kind.OK));

      openLiveBoard();
      getPage().keyboard().press("Control+k");
      getPage().locator("#ask").fill("review a1");

      assertThat(getPage().locator("#palette-state")).containsText("runs as typed");

      getPage().locator("#ask").press("Enter");

      assertThat(getPage().locator("#toasts .toast")).hasText("sweep ABC-1: checks success");
      verifyNoInteractions(getNaturalLanguage());
    }

    @Test
    void stopRunsNothingWhenTheHumanDeclinesItsConfirmation() {
      openLiveBoard();

      ask(getPage(), "stop");
      String asked = DialogsModel.dismissedQuestion(getPage());

      org.assertj.core.api.Assertions.assertThat(asked).contains("Interrupt every working session");
      assertThat(getPage().locator("#toasts .toast")).hasCount(0);
    }

    @Test
    void freeTextIsInterpretedAndTheBoardLeadsWithHowItWasUnderstood() {
      when(getNaturalLanguage().interpret("send the widget work out for review"))
          .thenReturn("understood as `ship a1` — Shipped ABC-1.");

      openLiveBoard();
      ask(getPage(), "send the widget work out for review");

      assertThat(getPage().locator("#toasts .toast"))
          .hasText("understood as `ship a1` — Shipped ABC-1.");
    }
  }

  @Nested
  class LaunchFormValidation {
    @Test
    void startingTaskWithNoProjectIsAllowedWhenPlanFirstIsTicked() {
      when(getLauncher().launchUnplaced(any()))
          .thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#plan").check();
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(getLauncher())
          .launchUnplaced(LaunchRequest.of("ABC-9").withMode("plan").withStrategy("fresh"));
    }

    @Test
    void startingTaskWithNoProjectAndNoPlanFirstSaysSoAndSendsNothing() {
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#launch-state"))
          .hasText("Choose a project, or start with plan first");
      verifyNoInteractions(getLauncher());
    }

    @Test
    void startingFreshFormSaysItNeedsTicketOrNotesAndSendsNothing() {
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#launch-state"))
          .hasText("Give a ticket, or notes saying what to do");
      verifyNoInteractions(getLauncher());
    }

    @Test
    void startingWithWordsInTheTicketFieldSaysTicketIsKeyOrUrlAndSendsNothing() {
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("fix the login page");
      getPage().locator("#project input[value=alpha]").check();
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#launch-state"))
          .hasText("A ticket is a key or a URL, not words");
      verifyNoInteractions(getLauncher());
    }

    @Test
    void startingNotesWithNoTicketAndNoProjectAmongSeveralSaysToChooseOneAndSendsNothing() {
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#notes").fill("fix the login page");
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#launch-state")).hasText("Choose a project for your notes");
      verifyNoInteractions(getLauncher());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "/api/tasks/say|{\"line\": \"hello\"}|'task'",
          "/api/tasks|{not json|not readable"
        })
    void malformedRequestIsRefusedInTheShapeEveryRefusalHas(
        String path, String body, String named) {
      APIResponse refused =
          getSession()
              .request()
              .post(
                  "http://localhost:" + getPort() + path,
                  RequestOptions.create()
                      .setHeader("Content-Type", "application/json")
                      .setHeader("Origin", "http://localhost:" + getPort())
                      .setData(body));

      org.assertj.core.api.Assertions.assertThat(refused.status()).isEqualTo(400);
      org.assertj.core.api.Assertions.assertThat(refused.text())
          .startsWith("{\"error\":")
          .contains(named)
          .doesNotContain("timestamp");
    }

    @ParameterizedTest
    @CsvSource({
      "filter, filter",
      "ref, ticket",
      "base-branch, base branch",
      "notes, instructions",
      "ask, command",
      "say, tell this session",
      "project, projects",
      "strategy, when the branch exists"
    })
    void everyFieldIsNamedWithoutLeaningOnItsPlaceholder(String id, String named) {
      openLiveBoard();

      assertThat(getPage().locator("#" + id)).hasAttribute("aria-label", Pattern.compile(named));
    }
  }

  @Nested
  class LaunchSubmission {
    @Test
    void sendsTheExtraInstructionsTypedForTheAgent() {
      when(getLauncher().launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();
      getPage().locator("#notes").fill("start with the failing test");
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(getLauncher())
          .launch(
              LaunchRequest.of("ABC-9")
                  .withProject("alpha")
                  .withStrategy("fresh")
                  .withNotes("start with the failing test"));
    }

    @Test
    void showsTheRefusalBesideStartAndKeepsEverythingTypedWhenTheLaunchCreatedNoTask() {
      when(getLauncher().launch(any()))
          .thenReturn(
              Launched.refused("error: read failed: ABC-9 (cause in the log) — no task created"));

      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();
      getPage().locator("#base-branch").fill("feature/parent");
      getPage().locator("#notes").fill("start with the failing test");
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#launch-state")).containsText("no task created");
      assertThat(getPage().locator("#launch-state")).hasClass(Pattern.compile("\\bbad\\b"));
      assertThat(getPage().locator("#launch-dialog")).hasAttribute("open", "");
      assertThat(getPage().locator("#launch-choices")).isHidden();
      assertThat(getPage().locator("#ref")).hasValue("ABC-9");
      assertThat(getPage().locator("#base-branch")).hasValue("feature/parent");
      assertThat(getPage().locator("#notes")).hasValue("start with the failing test");
    }

    @Test
    void typedLaunchCarriesEveryModifierAndNotOnlyTheTicket() {
      when(getLauncher().launchLine(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      ask(getPage(), "do ABC-9 plan keep the API stable");

      assertThat(getPage().locator("#toasts .toast")).containsText("Started ABC-9.");
      verify(getLauncher()).launchLine("ABC-9 plan keep the API stable");
    }

    @Test
    void keepsTheTypedPaletteLineWhenTheLaunchItRanCreatedNoTask() {
      when(getLauncher().launchLine(any()))
          .thenReturn(Launched.refused("branch 'ABC-9' already exists in alpha (previous run)"));

      openLiveBoard();
      ask(getPage(), "do ABC-9");

      assertThat(getPage().locator("#toasts .toast")).containsText("already exists in alpha");
      assertThat(getPage().locator("#ask")).hasValue("do ABC-9");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Meta+Enter", "Control+Enter"})
    void commandEnterStartsTheTaskFromAnyFieldOfTheForm(String chord) {
      when(getLauncher().launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();

      getPage().locator("#ref").press(chord);

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9.");
    }

    @Test
    void secondCommandEnterDuringSlowLaunchStartsNoSecondTask() {
      CountDownLatch release = new CountDownLatch(1);
      when(getLauncher().launch(any()))
          .thenAnswer(_ -> {
            release.await();
            return Launched.created("ABC-9", "Started ABC-9.");
          });
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();

      getPage().locator("#ref").press("Meta+Enter");
      assertThat(getPage().locator("#launch button[type=submit]")).isDisabled();
      getPage().locator("#ref").press("Meta+Enter");
      release.countDown();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(getLauncher(), times(1)).launch(any());
    }
  }

  @Nested
  class LaunchRecreateOrResume {
    @ParameterizedTest
    @CsvSource({"recreate", "resume"})
    void offersToRecreateOrResumeWhenTheBranchExistsAndEachOneStartsTheTask(String strategy) {
      when(getLauncher()
              .launch(LaunchRequest.of("ABC-9").withProject("alpha").withStrategy("fresh")))
          .thenReturn(
              Launched.refused(
                  Launched.Reason.BRANCH_EXISTS, "branch 'ABC-9' already exists in alpha"));
      when(getLauncher()
              .launch(LaunchRequest.of("ABC-9").withProject("alpha").withStrategy(strategy)))
          .thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#launch-state")).containsText("already exists in alpha");
      getPage().locator("#launch-" + strategy).click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9.");
      assertThat(getPage().locator("#launch-dialog")).not().hasAttribute("open", "");
    }

    @Test
    void verbTypedAloneHandsOverToThePartOfTheBoardItNames() {
      openLiveBoard();
      ask(getPage(), "do");

      assertThat(getPage().locator("#ref")).isFocused();
      verifyNoInteractions(getLauncher(), getNaturalLanguage());
    }

    @Test
    void reviewRequestIsResumedFromAskWhichIsItsOnlyControl() {
      when(getLauncher().resume("https://host.example/mr/42"))
          .thenReturn(Launched.created("ABC-9", "Resumed ABC-9 on its existing branch"));

      openLiveBoard();
      ask(getPage(), "resume https://host.example/mr/42");

      assertThat(getPage().locator("#toasts .toast"))
          .hasText("Resumed ABC-9 on its existing branch");
      assertThat(button(getPage(), "Resume")).hasCount(0);
    }

    @Test
    void answersTasklessVerbItselfInsteadOfSendingItToTheModel() {
      openLiveBoard();
      getPage().keyboard().press("Control+k");
      getPage().locator("#ask").fill("ship");
      getPage()
          .evaluate(
              "() => document.getElementById('palette')"
                  + ".onsubmit(new SubmitEvent('submit', {cancelable: true}))");

      assertThat(getPage().locator("#palette-state")).containsText("ship needs a task");
      verifyNoInteractions(getNaturalLanguage());
    }
  }

  @Nested
  class ProjectChoice {
    @Test
    void offersEveryProjectAsBoxWithNoneTicked() {
      openLiveBoard();

      getPage().locator("#new-task").click();

      assertThat(getPage().locator("#project input[type=checkbox]")).hasCount(2);
      assertThat(getPage().locator("#project input:checked")).hasCount(0);
    }

    @Test
    void hoveringProjectShowsItsConfigurationAndTheAddressOfItsRepository() throws Exception {
      Files.createDirectories(BoardRootModel.ROOT.resolve("alpha"));
      new ProcessBuilder("git", "-C", BoardRootModel.ROOT.resolve("alpha").toString(), "init", "-q")
          .start()
          .waitFor();
      new ProcessBuilder(
              "git",
              "-C",
              BoardRootModel.ROOT.resolve("alpha").toString(),
              "remote",
              "add",
              "origin",
              "git@code.example:acme/alpha.git")
          .start()
          .waitFor();
      openLiveBoard();
      getPage().locator("#new-task").click();
      assertThat(getPage().locator("#project label").first())
          .hasAttribute("data-tip", Pattern.compile("remoteUrl: git@code.example:acme/alpha.git"));

      getPage().locator("#project label").first().hover();

      assertThat(getPage().locator("#tip")).containsText("baseBranch: origin/main");
      assertThat(getPage().locator("#tip")).containsText("deployBranch: dev");
      assertThat(getPage().locator("#tip"))
          .containsText("remoteUrl: git@code.example:acme/alpha.git");
    }

    @Test
    void offersTheProjectsByNameWhateverOrderJagtYmlListsThem() {
      openLiveBoard();

      getPage().locator("#new-task").click();

      assertThat(getPage().locator("#project label")).hasText(new String[] {"alpha", "beta"});
    }

    @Test
    void startingTaskInBothProjectsSendsThemInTheOrderJagtYmlListsThem() {
      when(getLauncher().launch(any()))
          .thenReturn(Launched.created("ABC-9", "Started ABC-9 in beta."));
      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();
      getPage().locator("#project input[value=beta]").check();

      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9 in beta.");
      verify(getLauncher())
          .launch(LaunchRequest.of("ABC-9").withProject("beta,alpha").withStrategy("fresh"));
    }

    @Test
    void startingTaskWithPickedProjectSendsThatProject() {
      when(getLauncher().launch(any()))
          .thenReturn(Launched.created("ABC-9", "Started ABC-9 in beta."));

      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=beta]").check();
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9 in beta.");
      verify(getLauncher())
          .launch(LaunchRequest.of("ABC-9").withProject("beta").withStrategy("fresh"));
    }

    @Test
    void theChosenBranchStrategyStaysChosenWhenTheBoardLearnsAnotherOne(Page page) {
      AtomicBoolean another = new AtomicBoolean();
      page.route(
          "**/api/tasks",
          route -> {
            var real = route.fetch();
            var extra = "{\"id\":\"aaa-extra\",\"hint\":\"extra\"},";
            var list = "\"branchStrategies\":[";
            var body = real.text().replaceFirst("\"branchStrategies\":\\[", list + extra);
            if (!another.get()) {
              body = real.text();
            }
            route.fulfill(new Route.FulfillOptions().setResponse(real).setBody(body));
          });
      page.navigate("http://localhost:" + getPort() + "/");
      page.locator("#new-task").click();
      page.locator("#strategy").selectOption("recreate");

      another.set(true);
      getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      assertThat(page.locator("#strategy option[value=aaa-extra]")).hasCount(1);
      assertThat(page.locator("#strategy")).hasValue("recreate");
    }

    @Test
    void startingTaskWithChosenBranchStrategySendsIt() {
      when(getLauncher().launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      getPage().locator("#new-task").click();
      getPage().locator("#ref").fill("ABC-9");
      getPage().locator("#project input[value=alpha]").check();
      getPage().locator("#strategy").selectOption("recreate");
      getPage().locator("#launch button[type=submit]").click();

      assertThat(getPage().locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(getLauncher())
          .launch(LaunchRequest.of("ABC-9").withProject("alpha").withStrategy("recreate"));
    }
  }
}
