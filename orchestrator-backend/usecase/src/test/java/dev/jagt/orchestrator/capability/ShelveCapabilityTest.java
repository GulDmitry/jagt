package dev.jagt.orchestrator.capability;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShelveCapabilityTest {

  @TempDir private Path root;
  private StateService state;

  @BeforeEach
  void aDeployedTaskOnTheWorkingList() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
  }

  @Test
  @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
  void firstPressShelvesAndSecondTakesTheTaskBack() {
    new ShelveCapability(state).run("ABC-1");
    boolean shelved = state.task("ABC-1").orElseThrow().ticket().shelved();
    new ShelveCapability(state).run("ABC-1");

    assertThat(shelved).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().ticket().shelved()).isFalse();
  }

  @Test
  @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
  void saysWhereTheTaskWentOnEachPress() {
    String shelved = new ShelveCapability(state).run("ABC-1").message();
    String back = new ShelveCapability(state).run("ABC-1").message();

    assertThat(shelved).isEqualTo("shelve ABC-1: it is on the shelf until you take it back");
    assertThat(back).isEqualTo("shelve ABC-1: it is back in its own group");
  }

  @Test
  @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
  void leavesTheStatusAlone() {
    new ShelveCapability(state).run("ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.DEPLOYED);
  }
}
