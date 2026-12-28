package dev.jagt.orchestrator.adapter.terminal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

abstract class CliEditorDriverContractTest {

  abstract EditorDriver withDiffCommand();

  abstract EditorDriver withoutDiffCommand();

  abstract List<String> launched();

  @Test
  void isPresentWhereAnEditorIsConfigured() {
    assertThat(withDiffCommand().present()).isTrue();
  }

  @Test
  void opensTheEditorOnThePathItIsGiven() {
    withDiffCommand().open(Path.of("/wt/abc-42"));

    assertThat(launched()).containsExactly("/wt/abc-42");
  }

  @Test
  void opensTheDiffOnBothPathsLeftFirst() {
    withDiffCommand().openDiff(Path.of("/left"), Path.of("/right"));

    assertThat(launched()).containsExactly("/left", "/right");
  }

  @Test
  void offersNoRefusalWhereTheDiffCommandIsSet() {
    assertThat(withDiffCommand().diffRefusal()).isEmpty();
  }

  @Test
  void refusesTheDiffAndLaunchesNothingWhereTheDiffCommandIsMissing() {
    EditorDriver editor = withoutDiffCommand();

    assertThat(editor.diffRefusal()).isPresent();
    assertThatThrownBy(() -> editor.openDiff(Path.of("/left"), Path.of("/right")))
        .isInstanceOf(PortFailure.class);
    assertThat(launched()).isEmpty();
  }
}
