package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import org.junit.jupiter.api.Test;

class TaskViewStopCardTest {

  @Test
  void liftSaysWhatTaskDoesNextWhenPressed() {
    assertThat(TaskAction.LIFT.hint())
        .contains("auto-review and the arbiter may move it again", "restarts the session");
  }
}
