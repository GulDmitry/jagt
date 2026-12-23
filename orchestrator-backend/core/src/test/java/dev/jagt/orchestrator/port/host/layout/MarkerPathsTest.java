package dev.jagt.orchestrator.port.host.layout;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MarkerPathsTest {

  @Test
  void keepsMarksInTheFolderOfTheDefaultStateFile() {
    MarkerPaths markers = new MarkerPaths(new Layout(Path.of("/d"), null));

    assertThat(markers.token()).isEqualTo(Path.of("/d/jagt/master-token"));
    assertThat(markers.checkerVerdicts("qa")).isEqualTo(Path.of("/d/jagt/qa-verdicts"));
    assertThat(markers.flowsSetup("acceptance")).isEqualTo(Path.of("/d/jagt/setup-acceptance"));
  }

  @Test
  void followsConfiguredStateFileWithJagtsMarksBesideIt() {
    MarkerPaths markers = new MarkerPaths(new Layout(Path.of("/d"), Path.of("/s/own.json")));

    assertThat(markers.actStopped()).isEqualTo(Path.of("/s/act-stopped"));
  }
}
