package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterPanelTest {

  @TempDir private Path worktree;

  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);

  private MasterPanel panel;

  @BeforeEach
  void wirePanel() {
    panel = new MasterPanel(mock(PanelReview.class), mock(PanelPlan.class), sources);
  }

  @ParameterizedTest
  @CsvSource({"PLAN_PENDING, true", "REVIEW_PENDING, false"})
  void holdsOnlyPlanBackByTheQuestionAskedOfIt(TaskStatus status, boolean held) {
    TaskState task = TaskStateBuilder.of("proj", worktree.toString(), status).build();
    when(sources.fingerprints().planAsked("ABC-1", task)).thenReturn(true);

    boolean planAsked = panel.planAsked("ABC-1", task);

    assertThat(planAsked).isEqualTo(held);
  }

  @ParameterizedTest
  @CsvSource({"true", "false"})
  void isPreShipPendingAsTheRoundsQuotesSay(boolean pending) {
    when(sources.quotes().preShipPending("ABC-1")).thenReturn(pending);

    assertThat(panel.preShipPending("ABC-1")).isEqualTo(pending);
  }
}
