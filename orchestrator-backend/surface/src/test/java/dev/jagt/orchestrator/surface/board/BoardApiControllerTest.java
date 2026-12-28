package dev.jagt.orchestrator.surface.board;

import static dev.jagt.orchestrator.surface.board.BoardApiWorldModel.boardApi;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.command.CommandReference;
import dev.jagt.orchestrator.service.task.TaskViews;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoardApiControllerTest {

  private final BoardApiController api =
      boardApi(mock(TaskViews.class))
          .withCommands(
              List.of(
                  new FakeDeclaredCommand("stats", "what the calls cost", true, 100),
                  new FakeDeclaredCommand("do", "start a task", false, 40)))
          .build();

  @Test
  void servesEveryVerbThePaletteMustBeAbleToCompleteAndValidate() {
    var ids = api.commands().stream().map(CommandReference.Verb::id).toList();

    assertThat(ids)
        .contains(
            "ship", "sweep", "code", "diff", "deploy", "revert", "respawn", "done", "focus", "do",
            "stats");
  }

  @Test
  void saysWhichVerbsAreNothingWithoutTaskToApplyThemTo() {
    assertThat(
            api.commands().stream()
                .filter(CommandReference.Verb::takesTask)
                .map(CommandReference.Verb::id))
        .contains("ship")
        .doesNotContain("do", "stats");
  }

  @Test
  void offersTheEverydayVerbsBeforeTheRareOnes() {
    var ids = api.commands().stream().map(CommandReference.Verb::id).toList();

    assertThat(ids).startsWith("sweep", "ship", "do");
    assertThat(ids.indexOf("ship")).isLessThan(ids.indexOf("focus"));
    assertThat(ids.indexOf("deploy")).isLessThan(ids.indexOf("done"));
  }

  @Test
  void servesReportUnderTheIdOfTheCommandThatProducesIt() {
    assertThat(api.report("stats", null)).isEqualTo("stats report");
  }

  @Test
  void passesWhatTheBoardAsksAboutToTheCommandItself() {
    assertThat(api.report("stats", "a1")).isEqualTo("stats report about a1");
  }

  @Test
  void refusesToRunCommandThatIsNotReport() {
    assertThatThrownBy(() -> api.report("do", null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No report 'do'");
  }

  @Test
  void runsCommandThatIsNotReportWithWhatWasTypedAfterIt() {
    assertThat(api.execute("do", "a1", null).message()).isEqualTo("do report about a1");
  }

  @Test
  void refusesToRunReportAsCommand() {
    assertThatThrownBy(() -> api.execute("stats", null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No command 'stats' to run");
  }

  @Test
  void runsReportsSentWithBodiesAsPresses() {
    assertThat(api.execute("stats", "a1", "{}").message()).isEqualTo("stats report about a1");
  }
}
