package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class WithheldPreconditionTest {

  private final TaskStore tasks = mock(TaskStore.class);
  private final TaskState approved =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED).build();
  private final AtomicInteger ran = new AtomicInteger();

  @Test
  void runsBeforeEveryOtherInterceptor() {
    assertThat(new WithheldPrecondition(TaskAction.DEPLOY, tasks).order())
        .isEqualTo(Integer.MIN_VALUE);
  }

  @Test
  @Tag("scenario:deploy-on-approval/deploy-is-withheld")
  void refusesDeployWithoutRunningItWhenTheTaskWithholdsIt() {
    TaskState withheld = approved.withTicket(t -> t.withWithheld("deploy", true));
    when(tasks.task("ABC-42")).thenReturn(Optional.of(withheld));
    WithheldPrecondition precondition = new WithheldPrecondition(TaskAction.DEPLOY, tasks);

    assertThatThrownBy(() ->
            precondition.around(
                "ABC-42",
                () -> {
                  ran.incrementAndGet();
                  return Outcome.ok("done", "stamp");
                }))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("release ABC-42 deploy");
    assertThat(ran).hasValue(0);
  }

  @Test
  @Tag("scenario:deploy-on-approval/deploy-is-withheld")
  void runsDeployWhenOnlyAnotherTaskWithholdsIt() {
    when(tasks.task("ABC-43")).thenReturn(Optional.of(approved));
    WithheldPrecondition precondition = new WithheldPrecondition(TaskAction.DEPLOY, tasks);

    precondition.around(
        "ABC-43",
        () -> {
          ran.incrementAndGet();
          return Outcome.ok("done", "stamp");
        });

    assertThat(ran).hasValue(1);
  }

  @Test
  @Tag("scenario:deploy-on-approval/the-action-is-released")
  void runsDeployOnceTheTaskReleasedIt() {
    TaskState withheld = approved.withTicket(t -> t.withWithheld("deploy", true));
    TaskState released = withheld.withTicket(t -> t.withWithheld("deploy", false));
    when(tasks.task("ABC-42")).thenReturn(Optional.of(released));
    WithheldPrecondition precondition = new WithheldPrecondition(TaskAction.DEPLOY, tasks);

    precondition.around(
        "ABC-42",
        () -> {
          ran.incrementAndGet();
          return Outcome.ok("done", "stamp");
        });

    assertThat(ran).hasValue(1);
  }

  @Test
  void leavesShipAloneWhenOnlyDeployIsWithheld() {
    TaskState withheld = approved.withTicket(t -> t.withWithheld("deploy", true));
    when(tasks.task("ABC-42")).thenReturn(Optional.of(withheld));
    WithheldPrecondition precondition = new WithheldPrecondition(TaskAction.SHIP, tasks);

    precondition.around(
        "ABC-42",
        () -> {
          ran.incrementAndGet();
          return Outcome.ok("done", "stamp");
        });

    assertThat(ran).hasValue(1);
  }
}
