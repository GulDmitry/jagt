package dev.jagt.orchestrator.command.builtin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class TaskWithholdingTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @TempDir private Path root;

  private StateService state;
  private TaskWithholding withholding;

  @BeforeEach
  void putsApprovedTaskInTheStore() {
    state =
        new StateService(
            new JsonMapper(),
            new Layout(root.resolve("data"), root.resolve("state.json")),
            REDUCER,
            _ -> {});
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build());
    withholding = new TaskWithholding(state);
  }

  @Test
  void withholdsDeployWhenNoActionIsNamedAndDeployIsTheOnlyOneOffered() {
    withholding.withhold("ABC-42", "");

    assertThat(state.task("ABC-42").orElseThrow().ticket().withheld()).containsExactly("deploy");
  }

  @Test
  void tellsTheHumanWhichActionIsWithheldAndHowToReleaseIt() {
    String told = withholding.withhold("ABC-42", "deploy");

    assertThat(told).isEqualTo("`deploy` is withheld on ABC-42: nothing runs it until `release`.");
  }

  @Test
  void tellsTheHumanWhichActionIsReleased() {
    withholding.withhold("ABC-42", "deploy");

    String told = withholding.release("ABC-42", "deploy");

    assertThat(told).isEqualTo("`deploy` is released on ABC-42.");
  }

  @Test
  void releasesTheActionTheTaskWithholds() {
    withholding.withhold("ABC-42", "deploy");

    withholding.release("ABC-42", "deploy");

    assertThat(state.task("ABC-42").orElseThrow().ticket().withheld()).isEmpty();
  }

  @Test
  @Tag("scenario:deploy-on-approval/an-action-nobody-may-withhold")
  void refusesToWithholdDoneNamingDeployAndWritesNothing() {
    assertThatThrownBy(() -> withholding.withhold("ABC-42", "done"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("deploy");
    assertThat(state.task("ABC-42").orElseThrow().ticket().withheld()).isEmpty();
  }

  @Test
  void refusesToReleaseWhereNothingIsWithheld() {
    assertThatThrownBy(() -> withholding.release("ABC-42", ""))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("no action to release");
  }

  @Test
  void refusesAnUnknownTask() {
    assertThatThrownBy(() -> withholding.withhold("ABC-99", "deploy")).isInstanceOf(Refusal.class);
  }
}
