package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRequestsTest {

  private static final String REQUEST =
      "https://gitlab.example.invalid/acme/shop/-/merge_requests/3823";

  private final RequestsOwed owed = mock(RequestsOwed.class);

  @TempDir private Path root;

  private SessionRequests sessions;

  @BeforeEach
  void taskInProgress() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS).build());
    when(owed.owes(TaskStatus.REVIEW_PENDING)).thenReturn(true);
    sessions = new SessionRequests(state, owed);
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void linksTheRequestTheHostHoldsFromTheBranchWhereTheHandBackNamesNone() {
    when(owed.read(any(), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>(REQUEST)));
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, null, Map.of());

    AgentStatusMessage linked = sessions.linked(said, "ABC-42");

    assertThat(linked.request().reviewRequests()).containsExactly(Map.entry("shop", REQUEST));
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void refusesHandBackOfPushedBranchTheHostHoldsNoRequestFrom() {
    when(owed.read(any(), eq("ABC-42"), any())).thenReturn(Map.of("shop", new Reading.Read<>("")));
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, null, Map.of());

    assertThatThrownBy(() -> sessions.linked(said, "ABC-42"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("reviewRequestUrl");
  }

  @Test
  void letsHandBackLandWhereNoProjectOwesRequest() {
    when(owed.read(any(), eq("ABC-42"), any())).thenReturn(Map.of());
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
  }

  @Test
  void asksNoHostWhereTheReportNamesItsRequest() {
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, REQUEST, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
    verify(owed, never()).read(any(), any(), any());
  }

  @Test
  void asksNoHostForReportThatHandsNothingBack() {
    AgentStatusMessage said =
        new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
    verify(owed, never()).read(any(), any(), any());
  }

  @Test
  void passesProjectsTheReportLinksAsNamed() {
    when(owed.read(any(), eq("ABC-42"), any())).thenReturn(Map.of());

    sessions.linked(
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of("api", REQUEST)),
        "ABC-42");

    verify(owed).read(any(), eq("ABC-42"), eq(Set.of("api")));
  }

  @Test
  void refusesNoCiPollingReportWhichTheProtocolAlreadyJudges() {
    when(owed.read(any(), eq("ABC-42"), any())).thenReturn(Map.of("shop", new Reading.Read<>("")));
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
  }
}
