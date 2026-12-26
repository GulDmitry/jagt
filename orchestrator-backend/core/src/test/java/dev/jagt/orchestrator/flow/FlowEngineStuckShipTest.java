package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FlowEngineStuckShipTest {

  private final ReducingStore stateService = mock(ReducingStore.class);
  private final AgentPresence sessions = mock(AgentPresence.class);

  private final TaskState shipping =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build();

  private final FlowEngine engine =
      TestFlowEngineBuilder.engine()
          .build(
              stateService,
              sessions,
              new Capabilities(List.of(new StuckShipCapability()), List.of()));

  @BeforeEach
  void stuckTaskIsKnownByItsId() {
    when(stateService.canonicalTaskId("ABC-1")).thenReturn("ABC-1");
    when(stateService.task("ABC-1")).thenReturn(Optional.of(shipping));
  }

  @Test
  void refusesToShipAgainWhileItsAgentRunsAsTheProbeAnswersAtTheMomentOfTheRun() {
    when(sessions.agentLive("ABC-1")).thenReturn(new Reading.Read<>(true));

    assertThatThrownBy(() -> engine.run("ABC-1", TaskAction.SHIP))
        .asInstanceOf(type(Refusal.class))
        .satisfies(refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.NOT_AVAILABLE));
  }

  @Test
  void shipsStuckTaskAgainWhenTheProbeSaysItsAgentIsGone() {
    when(sessions.agentLive("ABC-1")).thenReturn(new Reading.Read<>(false));

    assertThat(engine.run("ABC-1", TaskAction.SHIP)).isEqualTo("shipped again");
  }

  @Test
  void refusesToShipStuckTaskWhoseSessionWindowCouldNotBeRead() {
    when(sessions.agentLive("ABC-1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThatThrownBy(() -> engine.run("ABC-1", TaskAction.SHIP))
        .asInstanceOf(type(Refusal.class))
        .satisfies(refusal -> assertThat(refusal.getMessage()).contains("window was not read"));
  }

  private static final class StuckShipCapability implements TaskCapability {

    @Override
    public TaskAction action() {
      return TaskAction.SHIP;
    }

    @Override
    public Outcome run(String taskId) {
      return Outcome.ok("shipped again");
    }
  }
}
