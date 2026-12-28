package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TaskStateWithheldTest {

  private final JsonMapper mapper = JsonMapper.builder().build();

  @Test
  @Tag("scenario:deploy-on-approval/a-restart")
  void keepsWhatTheTaskWithholdsWhenItIsStoredAndReadBack() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withTicket(t -> t.withWithheld("deploy", true));

    TaskState read = mapper.readValue(mapper.writeValueAsString(task), TaskState.class);

    assertThat(read.ticket().withholds("deploy")).isTrue();
  }

  @Test
  void withholdsNothingForTaskStoredBeforeAnythingWasWithheld() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build();

    String stored = mapper.writeValueAsString(task);

    assertThat(stored).doesNotContain("withheld");
    assertThat(mapper.readValue(stored, TaskState.class).ticket().withheld()).isEmpty();
  }

  @Test
  void listsEachWithheldActionOnceInOrder() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withTicket(t -> t.withWithheld("ship", true))
            .withTicket(t -> t.withWithheld("deploy", true))
            .withTicket(t -> t.withWithheld("ship", true));

    assertThat(task.ticket().withheld()).containsExactly("deploy", "ship");
  }
}
