package dev.jagt.orchestrator.capability.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class RepoCapabilityTest {

  private final RepoAttachment attachment = mock(RepoAttachment.class);

  @Test
  void handsTheSessionBackToWorkOnceTheRepositoryIsAddedAndTheSessionTold() {
    when(attachment.attach("ABC-7"))
        .thenReturn("add-repo ABC-7: registry is at /wt; the session was told");

    Outcome outcome = new RepoCapability(attachment).run("ABC-7");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
  }

  @Test
  void refusesWithTheCauseOnTheCardWhenTheWorktreeCouldNotBeCut() {
    when(attachment.attach("ABC-7")).thenThrow(new PortFailure("git: fetch failed"));

    Outcome outcome = new RepoCapability(attachment).run("ABC-7");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
    assertThat(outcome.stamp()).isEqualTo("add-repo failed: git: fetch failed");
    assertThat(outcome.stampMeans()).isEqualTo(AgentReport.QUESTION);
  }

  @Test
  void refusesNamedProjectTheTaskAlreadyWorksIn() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("api", "/wt"), TaskRepo.of("registry", "/wt2")))
            .build();

    assertThatThrownBy(() -> new RepoCapability(attachment).vet("ABC-7", task, "registry"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("already works in registry");
  }

  @Test
  void recordsTheProjectHumanNamesAsTheTasksRequestBeforeItAttaches() {
    when(attachment.attach("ABC-7"))
        .thenReturn("add-repo ABC-7: registry is at /wt2; the session was told");

    Outcome outcome = new RepoCapability(attachment).run("ABC-7", "registry");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    InOrder order = inOrder(attachment);
    order.verify(attachment).ask("ABC-7", "registry");
    order.verify(attachment).attach("ABC-7");
  }
}
