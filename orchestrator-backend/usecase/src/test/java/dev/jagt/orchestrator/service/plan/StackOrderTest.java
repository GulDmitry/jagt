package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.task.plan.Probe;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class StackOrderTest {

  private final WorktreeContainers containers = mock(WorktreeContainers.class);
  private final StackOrder order = new StackOrder(containers);

  @Test
  @Tag("scenario:acceptance-probes/an-exec-with-no-stack-up-or-the-stack-started-first")
  void refusesStackProbeWhenNoProbeStartedTheStack() {
    List<String> enter = List.of("stack", "enter", "app", "./check");
    when(containers.enters(enter)).thenReturn(true);
    when(containers.startCommand()).thenReturn(Optional.of("stack up --wait"));

    List<Probe> probes = List.of(Probe.specified(Probe.Kind.COMMAND, null, enter, 0));

    assertThat(order.violationsIn(probes))
        .singleElement()
        .asString()
        .contains("stack enter app ./check", "list `command stack up --wait`");
  }

  @Test
  @Tag("scenario:acceptance-probes/an-exec-with-no-stack-up-or-the-stack-started-first")
  void refusesStackProbeWhenTheStackWasStartedForAnotherRepository() {
    List<String> start = List.of("stack", "up");
    List<String> enter = List.of("stack", "enter", "app");
    when(containers.starts(start)).thenReturn(true);
    when(containers.enters(enter)).thenReturn(true);
    when(containers.startCommand()).thenReturn(Optional.of("stack up --wait"));

    List<Probe> probes =
        List.of(
            Probe.specified(Probe.Kind.COMMAND, "api", start, 0),
            Probe.specified(Probe.Kind.COMMAND, "web", enter, 0));

    assertThat(order.violationsIn(probes))
        .singleElement()
        .asString()
        .contains("list `command repo=web stack up --wait`");
  }

  @Test
  void refusesStackProbeListedBeforeTheProbeThatStartsTheStack() {
    List<String> start = List.of("stack", "up");
    List<String> enter = List.of("stack", "enter", "app");
    when(containers.starts(start)).thenReturn(true);
    when(containers.enters(enter)).thenReturn(true);
    when(containers.startCommand()).thenReturn(Optional.of("stack up --wait"));

    List<Probe> probes =
        List.of(
            Probe.specified(Probe.Kind.COMMAND, null, enter, 0),
            Probe.specified(Probe.Kind.COMMAND, null, start, 0));

    assertThat(order.violationsIn(probes)).hasSize(1);
  }

  @Test
  @Tag("scenario:acceptance-probes/an-exec-with-no-stack-up-or-the-stack-started-first")
  void acceptsStackProbeAfterTheProbeOfTheSameRepositoryThatStartsTheStack() {
    List<String> start = List.of("stack", "up");
    List<String> enter = List.of("stack", "enter", "app");
    when(containers.starts(start)).thenReturn(true);
    when(containers.enters(enter)).thenReturn(true);

    List<Probe> probes =
        List.of(
            Probe.specified(Probe.Kind.COMMAND, "web", start, 0),
            Probe.specified(Probe.Kind.COMMAND, "web", enter, 0));

    assertThat(order.violationsIn(probes)).isEmpty();
  }

  @Test
  void refusesNothingWhereTheHostHasNoContainers() {
    List<Probe> probes = List.of(Probe.specified(Probe.Kind.COMMAND, null, List.of("./check"), 0));

    assertThat(order.violationsIn(probes)).isEmpty();
  }
}
