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
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class BoardPaletteAndLaunchTest extends BoardPageContext {

  @Autowired
  BoardPaletteAndLaunchTest(BreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Nested
  class PaletteCommands {
    @ParameterizedTest
    @CsvSource({"Macintosh; Intel Mac OS X 10_15_7, ⌘K", "X11; Linux x86_64, Ctrl+K"})
    void thePaletteButtonNamesTheModifierOfTheHumansPlatform(String platform, String label) {
      session.addInitScript(
          "Object.defineProperty(navigator, 'userAgent', {get: () => 'Mozilla/5.0 ("
              + platform
              + ")'})");

      openBoard();

      assertThat(page.locator("#open-palette")).hasText(label);
    }

    @Test
    void thePaletteConfirmsLineItCanRunAsTyped() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();
      page.keyboard().press("Control+k");
      page.locator("#ask").fill("ship a1");

      assertThat(page.locator("#palette-state")).containsText("runs as typed");
    }

    @Test
    void thePaletteExecutesCommandItUnderstandsWithoutPayingForTheModel() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
      when(commands.press("ABC-1", TaskAction.SHIP, null))
          .thenReturn(new Pressed("Shipped ABC-1 — review request updated.", Outcome.Kind.OK));

      openLiveBoard();
      ask(page, "ship a1");

      assertThat(page.locator("#toasts .toast")).hasText("Shipped ABC-1 — review request updated.");
      verifyNoInteractions(naturalLanguage);
    }

    @Test
    void thePaletteSaysSoBeforeRunningWhenItCannotFindTheTask() {
      state.putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

      openLiveBoard();
      page.keyboard().press("Control+k");
      page.locator("#ask").fill("ship nope");

      assertThat(page.locator("#palette-state")).hasClass(Pattern.compile("\\bbad\\b"));
      assertThat(page.locator("#palette-state")).containsText("no task");
    }

    @Test
    void thePaletteJudgesLineTypedBeforeTheCommandsArrivedOnceTheyDo() {
      List<Route> verbs = new ArrayList<>();
      try (Page page = session.newPage()) {
        page.route("**/api/commands", verbs::add);
        page.navigate("http://localhost:" + port + "/");
        assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
        page.keyboard().press("Control+k");
        page.locator("#ask").fill("ship nope");

        verbs.get(0).resume();

        assertThat(page.locator("#palette-state")).hasClass(Pattern.compile("\\bbad\\b"));
      }
    }

    @Test
    void commandSentBeforeTheCommandsArrivedRunsOnceTheyDoWithoutPayingTheModel() {
      when(launcher.launchLine(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));
      List<Route> verbs = new ArrayList<>();
      try (Page page = session.newPage()) {
        page.route("**/api/commands", verbs::add);
        page.navigate("http://localhost:" + port + "/");
        assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
        ask(page, "do ABC-9 plan keep the API stable");

        verbs.get(0).resume();

        assertThat(page.locator("#toasts .toast")).containsText("Started ABC-9.");
        verifyNoInteractions(naturalLanguage);
      }
    }

    @Test
    void thePaletteRunsRetiredVerbItselfInsteadOfPayingTheModelForIt() {
      state.putTask(
          "ABC-1",
          alphaTask("ABC-1", TaskStatus.CI_POLLING)
              .mrUrl("https://host/x/merge_requests/7")
              .build());
      when(commands.press("ABC-1", TaskAction.SWEEP, null))
          .thenReturn(new Pressed("sweep ABC-1: checks success", Outcome.Kind.OK));

      openLiveBoard();
      page.keyboard().press("Control+k");
      page.locator("#ask").fill("review a1");

      assertThat(page.locator("#palette-state")).containsText("runs as typed");

      page.locator("#ask").press("Enter");

      assertThat(page.locator("#toasts .toast")).hasText("sweep ABC-1: checks success");
      verifyNoInteractions(naturalLanguage);
    }

    @Test
    void freeTextIsInterpretedAndTheBoardLeadsWithHowItWasUnderstood() {
      when(naturalLanguage.interpret("send the widget work out for review"))
          .thenReturn("understood as `ship a1` — Shipped ABC-1.");

      openLiveBoard();
      ask(page, "send the widget work out for review");

      assertThat(page.locator("#toasts .toast"))
          .hasText("understood as `ship a1` — Shipped ABC-1.");
    }
  }

  @Nested
  class LaunchFormValidation {
    @Test
    void startingTaskWithNoProjectIsAllowedWhenPlanFirstIsTicked() {
      when(launcher.launchUnplaced(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#plan").check();
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(launcher)
          .launchUnplaced(LaunchRequest.of("ABC-9").withMode("plan").withStrategy("fresh"));
    }

    @Test
    void startingTaskWithNoProjectAndNoPlanFirstSaysSoAndSendsNothing() {
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#launch-state"))
          .hasText("Choose a project, or start with plan first");
      verifyNoInteractions(launcher);
    }

    @Test
    void startingFreshFormSaysItNeedsTicketOrNotesAndSendsNothing() {
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#launch-state"))
          .hasText("Give a ticket, or notes saying what to do");
      verifyNoInteractions(launcher);
    }

    @Test
    void startingWithWordsInTheTicketFieldSaysTicketIsKeyOrUrlAndSendsNothing() {
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("fix the login page");
      page.locator("#project input[value=alpha]").check();
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#launch-state")).hasText("A ticket is a key or a URL, not words");
      verifyNoInteractions(launcher);
    }

    @Test
    void startingNotesWithNoTicketAndNoProjectAmongSeveralSaysToChooseOneAndSendsNothing() {
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#notes").fill("fix the login page");
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#launch-state")).hasText("Choose a project for your notes");
      verifyNoInteractions(launcher);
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
          session
              .request()
              .post(
                  "http://localhost:" + port + path,
                  RequestOptions.create()
                      .setHeader("Content-Type", "application/json")
                      .setHeader("Origin", "http://localhost:" + port)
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

      assertThat(page.locator("#" + id)).hasAttribute("aria-label", Pattern.compile(named));
    }
  }

  @Nested
  class LaunchSubmission {
    @Test
    void sendsTheExtraInstructionsTypedForTheAgent() {
      when(launcher.launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();
      page.locator("#notes").fill("start with the failing test");
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(launcher)
          .launch(
              LaunchRequest.of("ABC-9")
                  .withProject("alpha")
                  .withStrategy("fresh")
                  .withNotes("start with the failing test"));
    }

    @Test
    void showsTheRefusalBesideStartAndKeepsEverythingTypedWhenTheLaunchCreatedNoTask() {
      when(launcher.launch(any()))
          .thenReturn(
              Launched.refused("error: read failed: ABC-9 (cause in the log) — no task created"));

      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();
      page.locator("#base-branch").fill("feature/parent");
      page.locator("#notes").fill("start with the failing test");
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#launch-state")).containsText("no task created");
      assertThat(page.locator("#launch-state")).hasClass(Pattern.compile("\\bbad\\b"));
      assertThat(page.locator("#launch-dialog")).hasAttribute("open", "");
      assertThat(page.locator("#launch-choices")).isHidden();
      assertThat(page.locator("#ref")).hasValue("ABC-9");
      assertThat(page.locator("#base-branch")).hasValue("feature/parent");
      assertThat(page.locator("#notes")).hasValue("start with the failing test");
    }

    @Test
    void typedLaunchCarriesEveryModifierAndNotOnlyTheTicket() {
      when(launcher.launchLine(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      ask(page, "do ABC-9 plan keep the API stable");

      assertThat(page.locator("#toasts .toast")).containsText("Started ABC-9.");
      verify(launcher).launchLine("ABC-9 plan keep the API stable");
    }

    @Test
    void keepsTheTypedPaletteLineWhenTheLaunchItRanCreatedNoTask() {
      when(launcher.launchLine(any()))
          .thenReturn(Launched.refused("branch 'ABC-9' already exists in alpha (previous run)"));

      openLiveBoard();
      ask(page, "do ABC-9");

      assertThat(page.locator("#toasts .toast")).containsText("already exists in alpha");
      assertThat(page.locator("#ask")).hasValue("do ABC-9");
    }

    @Test
    void commandEnterStartsTheTaskFromAnyFieldOfTheForm() {
      when(launcher.launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();

      page.locator("#ref").press("Meta+Enter");

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9.");
    }

    @Test
    void secondCommandEnterDuringSlowLaunchStartsNoSecondTask() {
      CountDownLatch release = new CountDownLatch(1);
      when(launcher.launch(any()))
          .thenAnswer(_ -> {
            release.await();
            return Launched.created("ABC-9", "Started ABC-9.");
          });
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();

      page.locator("#ref").press("Meta+Enter");
      assertThat(page.locator("#launch button[type=submit]")).isDisabled();
      page.locator("#ref").press("Meta+Enter");
      release.countDown();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(launcher, times(1)).launch(any());
    }
  }

  @Nested
  class LaunchRecreateOrResume {
    @ParameterizedTest
    @CsvSource({"recreate", "resume"})
    void offersToRecreateOrResumeWhenTheBranchExistsAndEachOneStartsTheTask(String strategy) {
      when(launcher.launch(LaunchRequest.of("ABC-9").withProject("alpha").withStrategy("fresh")))
          .thenReturn(
              Launched.refused(
                  Launched.Reason.BRANCH_EXISTS, "branch 'ABC-9' already exists in alpha"));
      when(launcher.launch(LaunchRequest.of("ABC-9").withProject("alpha").withStrategy(strategy)))
          .thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#launch-state")).containsText("already exists in alpha");
      page.locator("#launch-" + strategy).click();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9.");
      assertThat(page.locator("#launch-dialog")).not().hasAttribute("open", "");
    }

    @Test
    void verbTypedAloneHandsOverToThePartOfTheBoardItNames() {
      openLiveBoard();
      ask(page, "do");

      assertThat(page.locator("#ref")).isFocused();
      verifyNoInteractions(launcher, naturalLanguage);
    }

    @Test
    void reviewRequestIsResumedFromAskWhichIsItsOnlyControl() {
      when(launcher.resume("https://host.example/mr/42"))
          .thenReturn(Launched.created("ABC-9", "Resumed ABC-9 on its existing branch"));

      openLiveBoard();
      ask(page, "resume https://host.example/mr/42");

      assertThat(page.locator("#toasts .toast")).hasText("Resumed ABC-9 on its existing branch");
      assertThat(button(page, "Resume")).hasCount(0);
    }

    @Test
    void answersTasklessVerbItselfInsteadOfSendingItToTheModel() {
      openLiveBoard();
      page.keyboard().press("Control+k");
      page.locator("#ask").fill("ship");
      page.evaluate(
          "() => document.getElementById('palette')"
              + ".onsubmit(new SubmitEvent('submit', {cancelable: true}))");

      assertThat(page.locator("#palette-state")).containsText("ship needs a task");
      verifyNoInteractions(naturalLanguage);
    }
  }

  @Nested
  class ProjectChoice {
    @Test
    void offersEveryProjectAsBoxWithNoneTicked() {
      openLiveBoard();

      page.locator("#new-task").click();

      assertThat(page.locator("#project input[type=checkbox]")).hasCount(2);
      assertThat(page.locator("#project input:checked")).hasCount(0);
    }

    @Test
    void hoveringProjectShowsItsConfigurationAndTheAddressOfItsRepository() throws Exception {
      Files.createDirectories(root.resolve("alpha"));
      new ProcessBuilder("git", "-C", root.resolve("alpha").toString(), "init", "-q")
          .start()
          .waitFor();
      new ProcessBuilder(
              "git",
              "-C",
              root.resolve("alpha").toString(),
              "remote",
              "add",
              "origin",
              "git@code.example:acme/alpha.git")
          .start()
          .waitFor();
      openLiveBoard();
      page.locator("#new-task").click();
      assertThat(page.locator("#project label").first())
          .hasAttribute("data-tip", Pattern.compile("remoteUrl: git@code.example:acme/alpha.git"));

      page.locator("#project label").first().hover();

      assertThat(page.locator("#tip")).containsText("baseBranch: origin/main");
      assertThat(page.locator("#tip")).containsText("deployBranch: dev");
      assertThat(page.locator("#tip")).containsText("remoteUrl: git@code.example:acme/alpha.git");
    }

    @Test
    void offersTheProjectsByNameWhateverOrderJagtYmlListsThem() {
      openLiveBoard();

      page.locator("#new-task").click();

      assertThat(page.locator("#project label")).hasText(new String[] {"alpha", "beta"});
    }

    @Test
    void startingTaskInBothProjectsSendsThemInTheOrderJagtYmlListsThem() {
      when(launcher.launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9 in beta."));
      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();
      page.locator("#project input[value=beta]").check();

      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9 in beta.");
      verify(launcher)
          .launch(LaunchRequest.of("ABC-9").withProject("beta,alpha").withStrategy("fresh"));
    }

    @Test
    void startingTaskWithPickedProjectSendsThatProject() {
      when(launcher.launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9 in beta."));

      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=beta]").check();
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9 in beta.");
      verify(launcher).launch(LaunchRequest.of("ABC-9").withProject("beta").withStrategy("fresh"));
    }

    @Test
    void startingTaskWithChosenBranchStrategySendsIt() {
      when(launcher.launch(any())).thenReturn(Launched.created("ABC-9", "Started ABC-9."));

      openLiveBoard();
      page.locator("#new-task").click();
      page.locator("#ref").fill("ABC-9");
      page.locator("#project input[value=alpha]").check();
      page.locator("#strategy").selectOption("recreate");
      page.locator("#launch button[type=submit]").click();

      assertThat(page.locator("#toasts .toast")).hasText("Started ABC-9.");
      verify(launcher)
          .launch(LaunchRequest.of("ABC-9").withProject("alpha").withStrategy("recreate"));
    }
  }
}
