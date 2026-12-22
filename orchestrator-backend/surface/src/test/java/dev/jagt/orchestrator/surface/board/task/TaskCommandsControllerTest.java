package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.surface.board.filter.RefusedRequests;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TaskCommandsControllerTest {

  private final CommandService commands = mock(CommandService.class);
  private final TaskLauncher launcher = mock(TaskLauncher.class);
  private final TaskRefs refs = mock(TaskRefs.class);
  private final TaskCommandsController api = new TaskCommandsController(commands, launcher, refs);
  private final RefusedRequests refusals = new RefusedRequests();

  @Nested
  class ActionPressResults {
    @Test
    void namesTheTaskThePressActedOn() {
      when(commands.press("p3", TaskAction.SWEEP, null))
          .thenReturn(new Pressed("sweep ABC-42: relayed", Outcome.Kind.OK));
      when(refs.of("p3")).thenReturn(new TaskRefs.Ref("ABC-42", "p3"));

      assertThat(api.act("p3", "sweep", null).about()).isEqualTo(new TaskRefs.Ref("ABC-42", "p3"));
    }

    @Test
    void executesAnActionByTheSameNameTheConsoleTakes() {
      when(commands.press("ABC-1", TaskAction.SHIP, null))
          .thenReturn(new Pressed("ship ABC-1: approval relayed", Outcome.Kind.OK));

      assertThat(api.act("ABC-1", "ship", null).message())
          .isEqualTo("ship ABC-1: approval relayed");
    }

    @Test
    void answersQuietWhenThePressDidNothing() {
      when(commands.press("ABC-1", TaskAction.SWEEP, null))
          .thenReturn(new Pressed("sweep ABC-1: unchanged", Outcome.Kind.NOTHING));

      assertThat(api.act("ABC-1", "sweep", null).quiet()).isTrue();
    }

    @Test
    void answersLoudWhenThePressDidItsWork() {
      when(commands.press("ABC-1", TaskAction.SHIP, null))
          .thenReturn(new Pressed("ship ABC-1: relayed", Outcome.Kind.OK));

      assertThat(api.act("ABC-1", "ship", null).quiet()).isFalse();
    }

    @Test
    void carriesTheProjectHumanTypedAfterTheTicketToTheSameAction() {
      when(commands.press("ABC-1", TaskAction.ADD_REPO, "beta"))
          .thenReturn(new Pressed("add-repo ABC-1: beta is at /wt", Outcome.Kind.OK));

      assertThat(api.act("ABC-1", "add-repo", "beta").message())
          .isEqualTo("add-repo ABC-1: beta is at /wt");
    }

    @Test
    void carriesNoCodeForRefusalNothingOnThePageBranchesOn() {
      var refused = refusals.refused(new IllegalStateException("ship: ABC-1 is DEPLOYED"));

      assertThat(refused.getBody()).containsOnlyKeys("error");
    }

    @Test
    void refusesAnUnknownActionIdRatherThanMappingItToSomethingNear() {
      assertThatThrownBy(() -> api.act("ABC-1", "shipit", null))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Unknown action 'shipit'");
      verifyNoInteractions(commands);
    }
  }

  @Nested
  class LaunchRefusals {
    @Test
    void namesTheRefusalKindSoStalePageCanTellItselfApartFromRealRefusal() {
      var refused =
          refusals.refused(new Refusal(Refusal.Code.NOT_AVAILABLE, "Deploy is not available"));

      assertThat(refused.getBody())
          .containsEntry("error", "Deploy is not available")
          .containsEntry("code", "ACTION_NOT_AVAILABLE");
    }

    @Test
    void refusesLaunchThatCreatedNoTaskLikeTheTypedDo() {
      LaunchRequest posted = LaunchRequest.of("ABC-42").withProject("demo");
      when(launcher.launch(posted)).thenReturn(Launched.refused("error: read failed: ABC-42"));

      assertThatThrownBy(() -> api.launch(posted))
          .isInstanceOfSatisfying(
              Refusal.class, refused -> assertThat(refused.code()).isEqualTo(Refusal.Code.STATE))
          .hasMessage("error: read failed: ABC-42");
    }

    @Test
    void namesBranchExistsRefusalSoThePopUpCanOfferRecreateAndResume() {
      LaunchRequest posted = LaunchRequest.of("ABC-42").withProject("demo");
      when(launcher.launch(posted))
          .thenReturn(
              Launched.refused(Launched.Reason.BRANCH_EXISTS, "branch 'ABC-42' already exists"));

      assertThatThrownBy(() -> api.launch(posted))
          .isInstanceOfSatisfying(
              Refusal.class,
              refused -> assertThat(refused.code()).isEqualTo(Refusal.Code.BRANCH_EXISTS));
    }

    @Test
    void logsEveryRefusedStartOnceAsWarningWithItsReason() {
      LaunchRequest posted = LaunchRequest.of("ABC-42").withProject("demo");
      when(launcher.launch(posted))
          .thenReturn(
              Launched.refused(Launched.Reason.BRANCH_EXISTS, "branch 'ABC-42' already exists"));

      try (FakeLogCapture log = new FakeLogCapture(TaskCommandsController.class)) {
        assertThatThrownBy(() -> api.launch(posted)).isInstanceOf(Refusal.class);

        assertThat(log.events()).hasSize(1);
        assertThat(log.events().getFirst().getLevel()).isEqualTo(Level.WARN);
        assertThat(log.events().getFirst().getKeyValuePairs())
            .extracting(pair -> pair.key + "=" + pair.value)
            .contains("ref=ABC-42", "project=demo", "cause=branch_exists");
      }
    }

    @Test
    void turnsRefusalIntoA400WithTheSentenceTheHumanShouldRead() {
      var response =
          refusals.refused(new IllegalStateException("ship: ABC-1 is DONE — nothing to ship onto"));

      assertThat(response.getStatusCode().value()).isEqualTo(400);
      assertThat(response.getBody())
          .containsEntry("error", "ship: ABC-1 is DONE — nothing to ship onto");
    }
  }

  @Nested
  class StartFormHandling {
    @Test
    void startsTaskThroughTheSameLauncherTheTypedCommandUses() {
      LaunchRequest posted =
          LaunchRequest.of("ABC-42")
              .withProject("demo")
              .withMode("plan")
              .withBaseBranch("feature/parent")
              .withNotes("with tests");
      when(launcher.launch(posted))
          .thenReturn(Launched.created("ABC-42", "Task ABC-42 initialized"));

      var result = api.launch(posted);

      assertThat(result.message()).isEqualTo("Task ABC-42 initialized");
    }

    @Test
    void namesTheTaskTheFormStarted() {
      LaunchRequest posted = LaunchRequest.of("ABC-42");
      when(launcher.launchUnplaced(posted))
          .thenReturn(Launched.created("ABC-42", "Task ABC-42 initialized"));
      when(refs.of("ABC-42")).thenReturn(new TaskRefs.Ref("ABC-42", "p3"));

      assertThat(api.launch(posted).about()).isEqualTo(new TaskRefs.Ref("ABC-42", "p3"));
    }

    @Test
    void treatsBlankModifiersAsAbsentSoAnEmptyFormFieldIsNotProjectNamedEmptyString() {
      when(launcher.launchUnplaced(any()))
          .thenReturn(Launched.created("ABC-42", "Task ABC-42 initialized"));

      api.launch(new LaunchRequest("  ABC-42 ", "", "", "", "", ""));

      verify(launcher).launchUnplaced(LaunchRequest.of("ABC-42"));
    }

    @Test
    void takesFormWithNoTicketToTheLauncherRatherThanHoldingRuleOfItsOwn() {
      LaunchRequest written =
          LaunchRequest.defaults().withProject("demo").withNotes("split the invoice mailer");
      when(launcher.launch(written))
          .thenReturn(Launched.created("split-the-invoice-mailer", "initialized"));

      var result =
          api.launch(
              LaunchRequest.of(" ").withProject("demo").withNotes("split the invoice mailer"));

      assertThat(result.message()).isEqualTo("initialized");
    }

    @Test
    void startsPlanFirstFormWithNoProjectWithoutTheRouterBeingAsked() {
      LaunchRequest posted = LaunchRequest.of("ABC-42").withMode("plan");
      when(launcher.launchUnplaced(posted))
          .thenReturn(Launched.created("ABC-42", "Task ABC-42 initialized"));

      var result = api.launch(posted);

      assertThat(result.message()).isEqualTo("Task ABC-42 initialized");
      verify(launcher, never()).launch(any());
    }
  }
}
