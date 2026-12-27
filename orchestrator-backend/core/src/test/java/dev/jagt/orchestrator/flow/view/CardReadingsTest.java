package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import org.junit.jupiter.api.Test;

class CardReadingsTest {

  @Test
  void namesWhatTheStartOfTheSessionWaitsOn() {
    TaskState starting =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withMark(Turn.START_WAITS, "the head of api is not pushed"));

    assertThat(CardReadings.waiting(starting)).isEqualTo("the head of api is not pushed");
  }
}
