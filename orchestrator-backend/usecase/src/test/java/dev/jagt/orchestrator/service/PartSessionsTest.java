package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartSessionsTest {

  private static final String PLAN =
      """
      ## Parts
      - [p1] proj: the endpoint
      - [p2] proj: the page (after: p1)
      ### p1
      the contract of p1
      ### p2
      the detail of p2
      """;

  @TempDir private Path root;

  private final AgentWindows windows = mock(AgentWindows.class);
  private final TaskArtifacts artifacts = mock(TaskArtifacts.class);
  private final PartPointing pointing = mock(PartPointing.class);
  private StateService state;
  private PartSessions sessions;

  @BeforeEach
  void holdsTwoPartsWherePageWaitsForEndpoint() {
    state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g ->
                g.withParts(
                    List.of(
                        PartRun.declared("p1", "proj", "the endpoint", List.of()),
                        PartRun.declared("p2", "proj", "the page", List.of("p1"))))));
    when(artifacts.read("ABC-42", "plan.md")).thenReturn(PLAN);
    when(windows.session("ABC-42")).thenReturn("jagt");
    sessions = new PartSessions(state, windows, artifacts, pointing);
  }

  @Test
  void tellsTheReopenedWindowToBePointedAtItsBriefAgain() {
    sessions.reopen("ABC-42", "p1");

    verify(pointing).forget("ABC-42~p1");
  }

  @Test
  void reopensOnlyThePartNamed() {
    sessions.reopen("ABC-42", "p2");

    verify(pointing).forget("ABC-42~p2");
    verify(pointing, never()).forget("ABC-42~p1");
  }

  @Test
  void opensNoSecondSessionForPartHoldingOpenWindow() {
    when(windows.running("jagt", "ABC-42~p1")).thenReturn(true);

    int opened = sessions.openReady("ABC-42");

    assertThat(opened).isZero();
    verify(windows, never()).openTab(any(), any(), any(), any(), any(), any());
  }

  @Test
  void worksPartInTheWorktreeOfItsOwnRepository() {
    TaskState multi =
        TaskStateBuilder.of("proj", "/main-wt", TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("other", "/other-wt"), TaskRepo.of("proj", "/proj-wt")))
            .build();
    PartRun part = PartRun.declared("p1", "proj", "the endpoint", List.of());

    Path worktree = sessions.worktreeOf(multi, part);

    assertThat(worktree).isEqualTo(Path.of("/proj-wt"));
  }

  @Test
  void opensOnlyThePartWhoseDependenciesEnded() throws Exception {
    int opened = sessions.openReady("ABC-42");

    assertThat(opened).isEqualTo(1);
    verify(windows).openTab(eq("ABC-42"), eq("ABC-42~p1"), any(), any(), any(), any());
    assertThat(Files.readString(root.resolve("task_context-p1.md")))
        .contains("the endpoint")
        .doesNotContain("the page");
    assertThat(root.resolve("task_context-p2.md")).doesNotExist();
  }

  @Test
  @Tag("scenario:task-flow/parts-ending-one-past-the-cap")
  void opensTheNextPartWithTheContractItNeedsWhenItsDependencyHandsBack() throws Exception {
    boolean all = sessions.ended("ABC-42", "p1");

    assertThat(all).isFalse();
    assertThat(Files.readString(root.resolve("task_context-p2.md")))
        .contains("the page")
        .contains("Contract from p1:\nthe contract of p1");
  }

  @Test
  void movesTheTaskOnOnlyWhenEveryPartEnded() {
    sessions.ended("ABC-42", "p1");

    boolean all = sessions.ended("ABC-42", "p2");

    assertThat(all).isTrue();
  }

  @Test
  void opensNoSessionForPartAskingTheHuman() {
    state.reduce(
        "ABC-42",
        (reducer, task) ->
            reducer
                .books()
                .partsSet(
                    task,
                    List.of(
                        PartRun.declared("p1", "proj", "the endpoint", List.of())
                            .withAsks("part p1 started fresh 11 times"))));

    int opened = sessions.openReady("ABC-42");

    assertThat(opened).isZero();
    verify(windows, never()).openTab(any(), any(), any(), any(), any(), any());
  }
}
