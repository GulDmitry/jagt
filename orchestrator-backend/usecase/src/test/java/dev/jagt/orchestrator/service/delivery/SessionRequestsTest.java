package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class SessionRequestsTest {

  private static final String REQUEST =
      "https://gitlab.example.invalid/acme/shop/-/merge_requests/3823";

  private final ShipModes modes = mock(ShipModes.class);
  private final BranchRequests requests = mock(BranchRequests.class);

  @TempDir private Path root;

  private SessionRequests sessions;

  @BeforeEach
  void taskInProgress() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS).build());
    sessions = new SessionRequests(state, modes, requests);
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void linksTheRequestTheHostHoldsFromTheBranchWhereTheHandBackNamesNone() {
    when(requests.unrecorded(any(), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>(REQUEST)));
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, null, Map.of());

    AgentStatusMessage linked = sessions.linked(said, "ABC-42");

    assertThat(linked.request().reviewRequests()).containsExactly(Map.entry("shop", REQUEST));
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void refusesHandBackOfPushedBranchTheHostHoldsNoRequestFrom() {
    when(requests.unrecorded(any(), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>("")));
    when(requests.pushed(TaskRepo.of("shop", "/wt"))).thenReturn(true);
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, null, Map.of());

    assertThatThrownBy(() -> sessions.linked(said, "ABC-42"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("reviewRequestUrl");
  }

  @Test
  void letsHandBackOfUnpushedBranchLandWithoutRequest() {
    when(requests.unrecorded(any(), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>("")));
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void letsHandBackLandWhereTheHostCouldNotBeRead() {
    when(requests.unrecorded(any(), eq("ABC-42"), any()))
        .thenReturn(
            Map.of("shop", new Reading.Unreadable<>(Observation.Cause.FAILED, "502 bad gateway")));
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
  }

  @Test
  void asksNoHostWhereTheReportNamesItsRequest() {
    AgentStatusMessage said =
        new AgentStatusMessage("REVIEW_PENDING", "MR 3823 open", null, REQUEST, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
    verifyNoInteractions(requests);
  }

  @Test
  void asksNoHostForReportThatHandsNothingBack() {
    AgentStatusMessage said =
        new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
    verifyNoInteractions(requests);
  }

  @Test
  void asksNoHostForProjectJagtShips() {
    when(modes.jagtShips("shop")).thenReturn(true);
    ArgumentCaptor<Predicate<String>> skipped = ArgumentCaptor.captor();
    when(requests.unrecorded(any(), eq("ABC-42"), skipped.capture())).thenReturn(Map.of());

    sessions.linked(
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of()), "ABC-42");

    assertThat(skipped.getValue()).accepts("shop");
  }

  @Test
  void asksNoHostForProjectTheReportLinks() {
    ArgumentCaptor<Predicate<String>> skipped = ArgumentCaptor.captor();
    when(requests.unrecorded(any(), eq("ABC-42"), skipped.capture())).thenReturn(Map.of());

    sessions.linked(
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of("api", REQUEST)),
        "ABC-42");

    assertThat(skipped.getValue()).accepts("api").rejects("shop");
  }

  @Test
  void refusesNoCiPollingReportWhichTheProtocolAlreadyJudges() {
    when(requests.unrecorded(any(), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>("")));
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    assertThat(sessions.linked(said, "ABC-42")).isSameAs(said);
  }
}
