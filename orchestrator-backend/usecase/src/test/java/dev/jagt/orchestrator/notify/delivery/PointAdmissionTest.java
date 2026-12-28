package dev.jagt.orchestrator.notify.delivery;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.notify.template.sphere.Values;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PointAdmissionTest {

  @TempDir private Path root;
  private final Routes routes = mock(Routes.class);
  private final Messages messages = mock(Messages.class);
  private final Standing deployed = new Standing(Point.DEPLOYED, "k1");
  private final Values requestOnly =
      new Values(
          Map.of(
              "request", () -> Optional.of("https://host.example/mr/1"),
              "branch", () -> Optional.of("")));
  private final Values branchOnly =
      new Values(
          Map.of(
              "request", () -> Optional.of(""),
              "branch", () -> Optional.of("main")));
  private StateService state;
  private PointAdmission admission;
  private TaskState task;

  @BeforeEach
  void aDeployedTaskAndTwoRoutes() {
    state = stateService().withRoot(root).build();
    task = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();
    state.putTask("ABC-1", task);
    admission = new PointAdmission(routes, messages, new DeliveryLedger(state, new FakeClock()));
    when(routes.of("deployed"))
        .thenReturn(
            List.of(
                new Routed(
                    new ChannelAddress("chat", "fake", "", List.of()),
                    "t",
                    "x",
                    Map.of("request", "present"),
                    Optional.empty()),
                new Routed(
                    new ChannelAddress("desk", "fake", "", List.of()),
                    "t",
                    "x",
                    Map.of("branch", "present"),
                    Optional.empty())));
  }

  @Test
  void makesDueOnlyTheChannelsWhoseConditionHolds() {
    when(messages.valuesOf(any(), any())).thenReturn(requestOnly);

    List<DeliveryRef> due = admission.admit("ABC-1", task, deployed);

    assertThat(due).extracting(DeliveryRef::channel).containsExactly("chat");
  }

  @Test
  void leavesPointUntoldWhileChannelWaitsOnItsCondition() {
    when(messages.valuesOf(any(), any())).thenReturn(requestOnly);

    admission.admit("ABC-1", task, deployed);

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().saidPoint("deployed", "k1"))
        .isFalse();
  }

  @Test
  void tellsThePointOnceNoChannelWaitsOnItsCondition() {
    when(messages.valuesOf(any(), any()))
        .thenReturn(
            new Values(
                Map.of(
                    "request", () -> Optional.of("https://host.example/mr/1"),
                    "branch", () -> Optional.of("main"))));

    admission.admit("ABC-1", task, deployed);

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().saidPoint("deployed", "k1"))
        .isTrue();
  }

  @Test
  void waitsOnlyOnChannelsNotYetOnRecordWhenItsConditionNoLongerHolds() {
    when(messages.valuesOf(any(), any())).thenReturn(requestOnly).thenReturn(branchOnly);
    admission.admit("ABC-1", task, deployed);
    TaskState afterFirst = state.task("ABC-1").orElseThrow();

    List<DeliveryRef> due = admission.admit("ABC-1", afterFirst, deployed);

    assertThat(due).extracting(DeliveryRef::channel).containsExactly("desk");
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().saidPoint("deployed", "k1"))
        .isTrue();
  }
}
