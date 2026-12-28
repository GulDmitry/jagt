package dev.jagt.orchestrator.service.plan;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.worktree.LineChange;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class PlanBaselineTest {

  @TempDir private Path root;

  private Path worktree;
  private PlanBaseline baseline;

  @BeforeEach
  void keepsPlansOfTaskWithOneWorktree() throws Exception {
    worktree = Files.createDirectories(root.resolve("wt"));
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    StateService state =
        new StateService(
            new JsonMapper(),
            paths.layout(),
            new TaskReducer(
                new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {}),
            _ -> {});
    state.putTask(
        "ABC-42", TaskStateBuilder.of("web", worktree.toString(), TaskStatus.PLAN_PENDING).build());
    baseline =
        new PlanBaseline(
            paths,
            new TaskArtifacts(state),
            (earlier, _) -> new LineChange(Set.of(), Map.of(0, List.of(earlier))));
  }

  @Test
  void marksNothingBeforeAnyPlanWasApproved() throws Exception {
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- a\n");

    LineChange change = baseline.since("ABC-42", "# Plan\n- a\n- b\n");

    assertThat(change.removed()).isEmpty();
  }

  @Test
  void comparesThePlanWithTheOneThatWasApproved() throws Exception {
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- a\n");
    baseline.keep("ABC-42");
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- a\n- b\n");

    LineChange change = baseline.since("ABC-42", "# Plan\n- a\n- b\n");

    assertThat(change.removed()).containsEntry(0, List.of("# Plan\n- a\n"));
  }

  @Test
  void comparesWithTheLatestApprovalOnceTheChangedPlanIsApprovedAgain() throws Exception {
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- a\n");
    baseline.keep("ABC-42");
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- a\n- b\n");
    baseline.keep("ABC-42");

    LineChange change = baseline.since("ABC-42", "# Plan\n- a\n- b\n");

    assertThat(change.removed()).containsEntry(0, List.of("# Plan\n- a\n- b\n"));
  }

  @Test
  void readsThePlanAsItWasApprovedNotAsTheSessionLaterEditedIt() throws Exception {
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- log only\n");
    baseline.keep("ABC-42");
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- guard too\n");

    String approved = baseline.approved("ABC-42");

    assertThat(approved).isEqualTo("# Plan\n- log only\n");
  }

  @Test
  void readsNoPlanBeforeAnyWasApproved() {
    assertThat(baseline.approved("ABC-42")).isEmpty();
  }

  @Test
  void keepFailsWhereTheApprovedPlanCannotBeWritten() throws Exception {
    Files.writeString(worktree.resolve("plan.md"), "# Plan\n- a\n");
    Files.createDirectories(orchestratorPaths().withRoot(root).build().planBaseline("ABC-42"));

    assertThatThrownBy(() -> baseline.keep("ABC-42")).isInstanceOf(UncheckedIOException.class);
  }

  @Test
  void marksNothingWhenTheApprovalFoundNoPlanFileToKeep() throws Exception {
    baseline.keep("ABC-42");

    assertThat(baseline.since("ABC-42", "# Plan\n").removed()).isEmpty();
  }
}
