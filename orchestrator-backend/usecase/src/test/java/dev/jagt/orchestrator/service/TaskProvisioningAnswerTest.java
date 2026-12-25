package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestTaskProvisioningBuilder.taskProvisioning;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.relay.InstructedStarts;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TaskProvisioningAnswerTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final NewTaskWorktrees worktrees = mock(NewTaskWorktrees.class);
  private final InstructedStarts sessions = mock(InstructedStarts.class);
  private StateService state;
  private TaskProvisioning provisioning;

  @BeforeEach
  void setUp() {
    var wired = taskProvisioning().withRoot(root).build(config, worktrees, sessions);
    state = wired.state();
    provisioning = wired.provisioning();
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(worktrees.cut(any(), any(), any())).thenReturn(List.of(TestNewRepoBuilder.proj().build()));
  }

  @Test
  void tellsTheCallerWhereTheAgentRunsAndWhatItWasCutFrom() {

    String answer = provisioning.initializeTask(NewTask.builder("ABC-1", "proj").build());

    assertThat(answer).isEqualTo("ABC-1 is a1 — agent running on ABC-1 from origin/main.");
  }

  @Test
  void tellsTheCallerTheTaskWasResumedAndNotCutFromBase() {

    String answer =
        provisioning.initializeTask(
            NewTask.builder("ABC-1", "proj").branchStrategy("resume").build());

    assertThat(answer).isEqualTo("ABC-1 is a1 — agent running on ABC-1 (resumed).");
  }

  @Test
  void keepsTheTaskRegisteredAndSaysSoWhenItsAgentSessionFailsToStart() {
    doThrow(new IllegalStateException("no tmux")).when(sessions).start(any(), any(), any(), any());

    String answer = provisioning.initializeTask(NewTask.builder("ABC-1", "proj").build());

    assertThat(answer)
        .isEqualTo(
            "Task ABC-1 registered and worktree created at /ABC-1-proj, but the agent session"
                + " failed to start: no tmux Fix the cause and call open_task_tab(\"ABC-1\") — do"
                + " NOT call initialize_task again.");
    assertThat(state.task("ABC-1")).isPresent();
  }

  @ParameterizedTest
  @CsvSource({"https://tracker/ABC-1,https://tracker/ABC-1", "'   ',"})
  void registersTheTicketLinkOnlyWhereOneWasGiven(String given, String registered) {

    provisioning.initializeTask(NewTask.builder("ABC-1", "proj").ticketUrl(given).build());

    assertThat(state.task("ABC-1").orElseThrow().ticket().ticketUrl()).isEqualTo(registered);
  }

  @Test
  void namesTheRemoteProjectSharesItsBranchesThrough() {
    when(config.project("proj"))
        .thenReturn(
            TestProjectConfigBuilder.projectConfig()
                .withBaseBranch("upstream/main")
                .withRemote("upstream")
                .build());

    assertThat(provisioning.remoteOf("proj")).isEqualTo(new Remote("upstream"));
  }

  @Test
  void remembersTheBaseBranchTheHumanNamedForTheReviewRequest() {
    when(worktrees.cut(any(), any(), any()))
        .thenReturn(
            List.of(
                TestNewRepoBuilder.proj()
                    .withWorktree(Path.of("/ABC-3-proj"))
                    .withBaseBranch("feature/parent")
                    .build()));

    provisioning.initializeTask(
        NewTask.builder("ABC-3", "proj").baseBranch("origin/feature/parent").build());

    assertThat(state.task("ABC-3").orElseThrow().ticket().baseBranch()).isEqualTo("feature/parent");
  }

  @Test
  void leavesTheBaseBranchUnsetWhenTheHumanNamedNone() {
    when(worktrees.cut(any(), any(), any()))
        .thenReturn(
            List.of(TestNewRepoBuilder.proj().withWorktree(Path.of("/ABC-4-proj")).build()));

    provisioning.initializeTask(NewTask.builder("ABC-4", "proj").build());

    assertThat(state.task("ABC-4").orElseThrow().ticket().baseBranch()).isNull();
  }
}
