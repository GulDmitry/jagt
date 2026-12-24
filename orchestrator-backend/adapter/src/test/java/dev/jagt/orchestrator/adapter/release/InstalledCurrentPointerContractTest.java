package dev.jagt.orchestrator.adapter.release;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.host.CurrentPointer;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

abstract class InstalledCurrentPointerContractTest {

  abstract CurrentPointer pointer();

  abstract Path installedRoot();

  abstract Path missingRoot();

  abstract String pointedAt(Path root) throws IOException;

  abstract boolean hasCurrent(Path root);

  @Test
  void namesTheVersionItWasPointedAt() throws Exception {
    pointer().point(installedRoot(), "0.25.0");

    assertThat(pointedAt(installedRoot())).isEqualTo("0.25.0");
  }

  @Test
  void namesTheLatestVersionPointedAt() throws Exception {
    pointer().point(installedRoot(), "0.24.1");
    pointer().point(installedRoot(), "0.25.0");

    assertThat(pointedAt(installedRoot())).isEqualTo("0.25.0");
  }

  @Test
  void failsForRootThatIsNotInstalledAndLeavesNoCurrent() {
    assertThatThrownBy(() -> pointer().point(missingRoot(), "0.25.0"))
        .isInstanceOf(IOException.class);
    assertThat(hasCurrent(missingRoot())).isFalse();
  }
}
