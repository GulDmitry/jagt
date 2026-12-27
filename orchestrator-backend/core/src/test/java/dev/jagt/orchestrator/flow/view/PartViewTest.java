package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartViewTest {

  @Test
  void listsEachPartOfTheTaskWithItsRepositoryAndState() {
    PartRun ended = PartRun.declared("p1", "api", "the endpoint", List.of()).withEnded(true);
    PartRun waiting = PartRun.declared("p2", "web", "the page", List.of("p1")).withEnded(false);
    PartRun blocked = PartRun.declared("p3", "docs", "the guide", List.of("p2"));
    TaskState task =
        TaskStateBuilder.of("p", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g -> g.withParts(List.of(ended, waiting, blocked)));

    assertThat(PartView.of(task))
        .containsExactly(
            new PartView("p1", "api", PartRun.State.ENDED),
            new PartView("p2", "web", PartRun.State.RUNNING),
            new PartView("p3", "docs", PartRun.State.WAITING));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "ASKING|part p2 (web) asks you",
        "ENDED|part p2 (web) ended",
        "RUNNING|part p2 (web) works",
        "WAITING|part p2 (web) waits for an earlier part"
      })
  void namesTheIdTheRepositoryAndWhatThePartIsDoing(PartRun.State state, String line) {
    assertThat(new PartView("p2", "web", state).line()).isEqualTo(line);
  }
}
