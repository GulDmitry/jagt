package dev.jagt.orchestrator.service.turn.end;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.turn.end.TestReportedTurnTaskBuilder.reportedTurnTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NotesDue;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TurnEndVerdictsRoleNotesTest {

  private final ConfigService config = mock(ConfigService.class);
  private final TurnTree turnTree = mock(TurnTree.class);
  private final NotesDue notes = new NotesDue(new FakeClock());

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void tellsTheHumanWhatTheRoleNotesWhetherOrNotTheTurnWasSentOn(boolean sentOn) {
    when(config.load()).thenReturn(ConfigFile.defaults());
    TaskState task = reportedTurnTask("/wt", TaskStatus.REVIEW_PENDING).build();

    TurnEndVerdict answered =
        new TurnEndVerdicts(config, notes, turnTree, List.of(_ -> Optional.of("with the role")))
            .of("ABC-1", task, new TurnEnding(sentOn, false, null));

    assertThat(answered).isEqualTo(new TurnEndVerdict.Tell("with the role"));
  }

  @Test
  void tellsTheHumanWhatTheRoleNotesWhileTheTurnWaitsOnBackgroundWork() {
    TaskState task = aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    TurnEndVerdict answered =
        new TurnEndVerdicts(config, notes, turnTree, List.of(_ -> Optional.of("with the role")))
            .of("ABC-1", task, new TurnEnding(false, true, null));

    assertThat(answered).isEqualTo(new TurnEndVerdict.Tell("with the role"));
  }

  @Test
  void saysNothingAtHandedBackRoundNoRoleNotes() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb ->
                wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(3_000L)))
            .build();

    TurnEndVerdict answered =
        new TurnEndVerdicts(config, notes, turnTree, List.of(_ -> Optional.empty()))
            .of("ABC-1", task, new TurnEnding(false, false, null));

    assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
  }
}
