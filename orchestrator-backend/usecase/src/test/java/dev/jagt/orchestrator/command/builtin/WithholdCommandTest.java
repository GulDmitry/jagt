package dev.jagt.orchestrator.command.builtin;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

class WithholdCommandTest {

  private final TaskWithholding withholding = mock(TaskWithholding.class);
  private final WithholdCommand command = new WithholdCommand(withholding);

  @Test
  void passesTheTaskAndTheActionTypedAfterIt() {
    command.run("ABC-42 deploy");

    verify(withholding).withhold("ABC-42", "deploy");
  }

  @Test
  void passesNoActionWhenOnlyTheTaskIsTyped() {
    command.run("ABC-42");

    verify(withholding).withhold("ABC-42", "");
  }

  @Test
  void releasesWhereTheTaskIsPrecededByRelease() {
    command.run("release ABC-42 deploy");

    verify(withholding).release("ABC-42", "deploy");
  }

  @Test
  void refusesReleaseNamingNoTask() {
    assertThatThrownBy(() -> command.run("release")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void refusesAnEmptyLineWithItsUsage() {
    assertThatThrownBy(() -> command.run(" ")).isInstanceOf(IllegalArgumentException.class);
  }
}
