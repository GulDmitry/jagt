package dev.jagt.orchestrator.service.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LiveReadsTest {

  private final Rounds rounds = mock(Rounds.class);
  private final SessionScreens screens = mock(SessionScreens.class);
  private final RoleResults results = mock(RoleResults.class);
  private final LiveReads reads = new LiveReads(rounds, screens, mock(SessionRoles.class), results);
  private final TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();

  @Test
  void roleResultsAreWhatTheResultsReaderFindsForTheTask() {
    List<TaskView.RoleResult> found =
        List.of(
            new TaskView.RoleResult("acceptance", AcceptanceEnding.DECLINED, "abc123", "u", 5L));
    when(results.of("ABC-42", task)).thenReturn(found);

    assertThat(reads.roleResults("ABC-42", task)).isEqualTo(found);
  }

  @Test
  void roundIsWhatTheRoundsReaderSaysOfTheTaskUnderTheConfig() {
    ConfigFile config = ConfigFile.defaults();
    RoundState left = RoundState.of(AgentReport.QUESTION, true);
    when(rounds.of(task, config)).thenReturn(left);

    assertThat(reads.round(task, config)).isEqualTo(left);
  }

  @Test
  void lastLineIsTheNewestNonBlankLineOfTheScreenStripped() {
    when(screens.screen("ABC-42")).thenReturn(new Reading.Read<>("old\n  newest  \n\n"));

    assertThat(reads.lastLine("ABC-42")).isEqualTo(Optional.of("newest"));
  }
}
