package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.config.MasterCases;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.role.SessionCases;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.MissLog;
import dev.jagt.orchestrator.service.presence.SessionWakes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class OwnStatusReportsTest {

  private static final String DEPLOY_CASE =
      """
      ## deploy

      step: deploy
      at: DEPLOYED
      by: jagt
      replies: IN_PROGRESS; plain, question
      The task is live.
      """;

  private final AgentStatusReports statusReports = mock(AgentStatusReports.class);
  private final HandBackDue due = mock(HandBackDue.class);
  private final CaseDoor door = mock(CaseDoor.class);
  private final Checkers checkers = new Checkers(new TaskChart(Composition.builtIn()));

  @TempDir Path root;

  private StateService state;
  private OwnStatusReports doorReports;
  private CaseDoor realDoor;
  private TaskTurns turns;
  private TaskStops stops;
  private ReportEffects effects;

  @BeforeEach
  void wireDoor() {
    state = stateService().withRoot(root).build();
    turns = new TaskTurns(state, new FakeClock(), checkers);
    stops = taskStops().withRoot(root).build(state, new FakeClock());
    effects =
        new ReportEffects(
            new SessionWakes(state, turns, new FakeClock()),
            turns,
            stops,
            InfraWaitProperties.defaults(),
            new LinkRefusals(new ReachLedger(), (task, line) -> "", state));
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    realDoor =
        new CaseDoor(
            new SessionCases(paths),
            new MasterCases(paths),
            state,
            new MissLog(
                new JsonMapper(), paths, Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC)),
            stops);
    doorReports = new OwnStatusReports(state, due, statusReports, realDoor, effects);
    state.putTask(
        "ABC-42", TaskState.builder("proj", root.toString(), TaskStatus.DEPLOYED).build());
    new TaskTurns(state, new FakeClock(), checkers)
        .opened("ABC-42", "deploy", "a1b2", TaskStatus.REVIEWED);
    when(statusReports.contextFor("ABC-42")).thenReturn(MessageContext.NONE);
  }

  @Test
  void refusesSessionsHandBackWhatTheWorktreeSaysIsOwed() {

    state.putTask(
        "ABC-1", TaskState.builder("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(statusReports.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    when(due.invalid(any())).thenReturn(Optional.empty());
    when(due.owed(any(), any()))
        .thenReturn(Optional.of("write task_notes.md before handing the round back"));
    OwnStatusReports reports = new OwnStatusReports(state, due, statusReports, door, effects);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThatThrownBy(() -> reports.report(handBack, "ABC-1"))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE))
        .hasMessage("write task_notes.md before handing the round back");
  }

  @Test
  void asksTheSessionToFixHandBackWhoseNotesAreInvalidRatherThanRefusingItForGood() {

    state.putTask(
        "ABC-1", TaskState.builder("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(statusReports.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    when(due.invalid(any())).thenReturn(Optional.of("task_notes.md names the model 'gpt'"));
    OwnStatusReports reports = new OwnStatusReports(state, due, statusReports, door, effects);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThatThrownBy(() -> reports.report(handBack, "ABC-1"))
        .isNotInstanceOf(Refusal.class)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("task_notes.md names the model 'gpt'");
  }

  @Test
  void tellsTheSessionItsForeignLink() {

    state.putTask(
        "ABC-1",
        TaskState.builder("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .repos(List.of(new TaskRepo("proj", root.toString(), "git@host:team/proj.git", null)))
            .build());
    when(statusReports.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    when(door.takes("ABC-1", TaskStatus.CI_POLLING, AgentReport.PLAIN)).thenReturn(true);
    List<String> said = new ArrayList<>();
    OwnStatusReports reports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            door,
            new ReportEffects(
                new SessionWakes(state, turns, new FakeClock()),
                turns,
                stops,
                InfraWaitProperties.defaults(),
                new LinkRefusals(
                    new ReachLedger(),
                    (task, line) -> {
                      said.add(line);
                      return "";
                    },
                    state)));

    reports.report(
        new AgentStatusMessage(
            "CI_POLLING", "shipped", null, "https://host/other/proj/-/merge_requests/9", Map.of()),
        "ABC-1");

    assertThat(said).singleElement().asString().contains("team/proj");
  }

  @Test
  void asksNoNotesOfReportTheMasterDoesNotRead() {

    state.putTask(
        "ABC-1", TaskState.builder("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(statusReports.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    AgentStatusMessage working =
        new AgentStatusMessage("IN_PROGRESS", "still going", null, null, Map.of());
    when(statusReports.report(working, "ABC-1")).thenReturn("Task ABC-1 -> IN_PROGRESS");
    when(door.takes("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.PLAIN)).thenReturn(true);
    OwnStatusReports reports = new OwnStatusReports(state, due, statusReports, door, effects);

    reports.report(working, "ABC-1");

    verifyNoInteractions(due);
  }

  @Test
  void passesPlanThroughWithoutAskingForNotes() {

    state.putTask(
        "ABC-1", TaskState.builder("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(statusReports.contextFor("ABC-1")).thenReturn(MessageContext.NONE);
    AgentStatusMessage plan =
        new AgentStatusMessage("PLAN_PENDING", "plan ready", null, null, Map.of());
    when(statusReports.report(plan, "ABC-1")).thenReturn("Task ABC-1 -> PLAN_PENDING");
    when(door.takes("ABC-1", TaskStatus.PLAN_PENDING, AgentReport.PLAIN)).thenReturn(true);
    OwnStatusReports reports = new OwnStatusReports(state, due, statusReports, door, effects);

    String answer = reports.report(plan, "ABC-1");

    assertThat(answer).isEqualTo("Task ABC-1 -> PLAN_PENDING");
  }

  @Test
  void appliesReplyCaseOfTheOpenTurnsStepTakes() throws Exception {

    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    AgentStatusMessage broke =
        new AgentStatusMessage("IN_PROGRESS", "the page 500s", null, null, Map.of());

    doorReports.report(broke, "ABC-42");

    verify(statusReports).report(broke, "ABC-42");
  }

  @Test
  void appliesPlainReportRestatingTheStatusAsNoteAndKeepsTheTurnOpen() throws Exception {

    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/cases.md"),
        DEPLOY_CASE.replace("IN_PROGRESS; plain, question", "REVIEW_PENDING; plain"));
    state.putTask(
        "ABC-42", TaskState.builder("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    turns.opened("ABC-42", "deploy", "a1b2", TaskStatus.REVIEWED);
    AgentStatusMessage note =
        new AgentStatusMessage("IN_PROGRESS", "still deploying", null, null, Map.of());

    when(statusReports.report(TaskStatus.IN_PROGRESS, "still deploying", "ABC-42"))
        .thenReturn("noted");

    String answer = doorReports.report(note, "ABC-42");

    assertThat(answer).isEqualTo("noted");
    verify(statusReports).report(TaskStatus.IN_PROGRESS, "still deploying", "ABC-42");
    verify(statusReports, never()).report(note, "ABC-42");
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isTrue();
    assertThat(root.resolve("records/misses.jsonl")).doesNotExist();
  }

  @Test
  void refusesReplyNoCaseOfTheOpenTurnsStepTakesAndAppliesNothing() throws Exception {

    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "fixed", null, null, Map.of());

    assertThatThrownBy(() -> doorReports.report(handBack, "ABC-42"))
        .isInstanceOfSatisfying(
            Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE));
    verify(statusReports, never()).report(handBack, "ABC-42");
  }

  @Test
  void recordsRefusedReplyWithTheStepWhatCameAndWhatTheCasesTake() throws Exception {

    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "fixed", null, null, Map.of());

    assertThatThrownBy(() -> doorReports.report(handBack, "ABC-42")).isInstanceOf(Refusal.class);

    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .isEqualTo(
            "{\"at\":1000,\"task\":\"ABC-42\",\"step\":\"deploy\",\"status\":\"DEPLOYED\",\"by\":"
                + "\"session\",\"got\":\"REVIEW_PENDING;"
                + " plain\",\"expected\":\"IN_PROGRESS; plain, question\"}\n");
  }

  @Test
  void stopsTheTaskForTheHumanOnReplyNoCaseTakes() throws Exception {

    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "fixed", null, null, Map.of());

    assertThatThrownBy(() -> doorReports.report(handBack, "ABC-42")).isInstanceOf(Refusal.class);

    assertThat(Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().stop()).trigger())
        .isEqualTo(TaskStop.Trigger.MISS);
  }
}
