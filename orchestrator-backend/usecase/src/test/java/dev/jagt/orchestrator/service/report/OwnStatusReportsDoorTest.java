package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.MissLog;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class OwnStatusReportsDoorTest {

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
  private final MessageContexts contexts = mock(MessageContexts.class);
  private final ReportEffects effects = mock(ReportEffects.class);
  private final ProtectedHandBack protectedPaths = mock(ProtectedHandBack.class);

  @TempDir private Path root;

  private StateService state;
  private OwnStatusReports doorReports;

  @BeforeEach
  void wireDoor() {
    state = stateService().withRoot(root).build();
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()).withData(root.toString()),
            FakeHost.machine());
    ReplyDoor realDoor =
        new ReplyDoor(
            new SessionCases(paths),
            state,
            new MissLog(new JsonMapper(), paths.recordPaths(), new FakeClock()));
    doorReports =
        new OwnStatusReports(
            state,
            due,
            statusReports,
            contexts,
            new ReportFollowUps(realDoor, effects, protectedPaths));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.DEPLOYED)
            .work(wb ->
                wb.turn(
                    Turn.none()
                        .relayed("deploy", "a1b2", "", 100)
                        .withMark(Turn.sentKey("deploy"), "REVIEWED")))
            .build());
    when(contexts.contextFor("ABC-42")).thenReturn(MessageContext.NONE);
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
        "ABC-42",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.turn(
                    Turn.none()
                        .relayed("deploy", "a1b2", "", 100)
                        .withMark(Turn.sentKey("deploy"), "REVIEWED")))
            .build());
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
  void stopsTheTaskForTheHumanOnReplyNoCaseTakes() throws Exception {

    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/cases.md"), DEPLOY_CASE);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "fixed", null, null, Map.of());

    assertThatThrownBy(() -> doorReports.report(handBack, "ABC-42")).isInstanceOf(Refusal.class);

    verify(effects).refused(any(), any());
  }
}
