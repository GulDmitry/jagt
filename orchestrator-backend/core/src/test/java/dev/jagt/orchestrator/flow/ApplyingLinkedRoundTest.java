package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApplyingLinkedRoundTest {

  @Test
  void stampsTheTaskActiveWhenTheRoundLandsOnOneOfItsRepos() {
    TaskState task =
        TaskStateBuilder.of("web", "/wt", TaskStatus.IN_PROGRESS)
            .standing(standing -> standing.lastActiveAt(7L))
            .build();

    TaskState linked =
        Applying.apply(
            task,
            new TaskEffect.LinksRequests(Map.of("web", "http://mr/1"), "", true),
            null,
            false,
            50L);

    assertThat(linked.standing().lastActiveAt()).isEqualTo(50L);
  }

  @Test
  void keepsTheTaskActivityWhenTheRoundNamesNoRepoOfIt() {
    TaskState task =
        TaskStateBuilder.of("web", "/wt", TaskStatus.IN_PROGRESS)
            .standing(standing -> standing.lastActiveAt(7L))
            .build();

    TaskState linked =
        Applying.apply(
            task,
            new TaskEffect.LinksRequests(Map.of("other", "http://mr/2"), "", true),
            null,
            false,
            50L);

    assertThat(linked.standing().lastActiveAt()).isEqualTo(7L);
  }
}
