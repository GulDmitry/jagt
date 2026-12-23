package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.capability.repo.TestRepoEngineBuilder.repoEngine;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoCapabilityEngineTest {

  private final RepoAttachment attachment = mock(RepoAttachment.class);

  @TempDir private Path root;

  private StateService state;
  private FlowEngine engine;

  @BeforeEach
  void engineOverStateInTheTempRoot() {
    state = stateService().withRoot(root).build();
    engine = repoEngine().build(state, new RepoCapability(attachment), mock(AgentPresence.class));
  }

  @Test
  void leavesTheRequestStandingAndTheCardAskingWhenThePressFails() {
    state.putTask(
        "ABC-7",
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.message("needs the registry").report(AgentReport.QUESTION))
            .ticket(tb -> tb.alias("a1"))
            .work(wb -> wb.repoRequest("registry"))
            .build());
    when(attachment.attach("ABC-7")).thenThrow(new PortFailure("git: fetch failed"));

    assertThatThrownBy(() -> engine.run("ABC-7", TaskAction.ADD_REPO))
        .isInstanceOf(IllegalStateException.class);

    TaskState task = state.task("ABC-7").orElseThrow();
    assertThat(task.work().repoRequest()).isEqualTo("registry");
    assertThat(task.standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
    assertThat(task.standing().message()).isEqualTo("add-repo failed: git: fetch failed");
    assertThat(task.standing().report()).isEqualTo(AgentReport.QUESTION);
  }

  @Test
  void putsTheTaskBackToWorkWhenThePressSucceeds() {
    state.putTask(
        "ABC-7",
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_FAILED)
            .standing(sb -> sb.message("needs the registry").report(AgentReport.QUESTION))
            .ticket(tb -> tb.alias("a1"))
            .work(wb -> wb.repoRequest("registry"))
            .build());
    when(attachment.attach("ABC-7"))
        .thenReturn("add-repo ABC-7: registry is at /wt2; the session was told");

    engine.run("ABC-7", TaskAction.ADD_REPO);

    assertThat(state.task("ABC-7").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void addsProjectHumanNamesToTaskThatAskedForNoneAndPutsItBackToWork() {
    state.putTask("ABC-7", aliasedTask("api", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(attachment.attach("ABC-7"))
        .thenReturn("add-repo ABC-7: registry is at /wt2; the session was told");

    engine.run("ABC-7", TaskAction.ADD_REPO, "registry");

    assertThat(state.task("ABC-7").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
    verify(attachment).vet("registry");
  }

  @Test
  void changesNothingWhenTheNamedProjectIsNotConfigured() {
    state.putTask("ABC-7", aliasedTask("api", "/wt", TaskStatus.REVIEW_PENDING).build());
    doThrow(Refusal.byState("Unknown project 'gamma'")).when(attachment).vet("gamma");

    assertThatThrownBy(() -> engine.run("ABC-7", TaskAction.ADD_REPO, "gamma"))
        .isInstanceOf(Refusal.class);

    TaskState task = state.task("ABC-7").orElseThrow();
    assertThat(task.work().repoRequest()).isNull();
    assertThat(task.standing().status()).isEqualTo(TaskStatus.REVIEW_PENDING);
    verify(attachment, never()).attach("ABC-7");
  }
}
