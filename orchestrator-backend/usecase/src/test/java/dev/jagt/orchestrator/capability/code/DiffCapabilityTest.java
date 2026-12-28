package dev.jagt.orchestrator.capability.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DiffCapabilityTest {

  private final CodeLauncher launcher = mock(CodeLauncher.class);
  private final EditorDriver editor = mock(EditorDriver.class);

  @Test
  void answersWithoutFailingWhenNoFolderDiffLauncherIsSet() {
    when(editor.diffRefusal())
        .thenReturn(Optional.of("orchestrator.editor-diff-command is not set"));

    Outcome outcome = new DiffCapability(launcher, editor).run("ABC-1");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("orchestrator.editor-diff-command");
    verifyNoInteractions(launcher);
  }

  @Test
  @Tag("scenario:platform/no-editor")
  void isOfferedOnlyWhereAnEditorIsChosen() {
    when(editor.present()).thenReturn(true, false);

    assertThat(new DiffCapability(launcher, editor).offered()).isTrue();
    assertThat(new DiffCapability(launcher, editor).offered()).isFalse();
  }

  @Test
  void opensTheDiffWhenLauncherIsSet() {
    when(editor.diffRefusal()).thenReturn(Optional.empty());
    when(launcher.open("ABC-1", CodeLauncher.Mode.DIFF)).thenReturn("Opened STATIC diff");

    Outcome outcome = new DiffCapability(launcher, editor).run("ABC-1");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    assertThat(outcome.message()).isEqualTo("Opened STATIC diff");
  }
}
