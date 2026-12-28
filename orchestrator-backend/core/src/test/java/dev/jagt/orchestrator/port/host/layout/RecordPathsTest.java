package dev.jagt.orchestrator.port.host.layout;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RecordPathsTest {

  @Test
  void keepsRecordsUnderTheDataFolderWhateverTheStateFile() {
    RecordPaths records = new RecordPaths(new Layout(Path.of("/d"), Path.of("/s/own.json")));

    assertThat(records.stops()).isEqualTo(Path.of("/d/records/stops.jsonl"));
    assertThat(records.stuck()).isEqualTo(Path.of("/d/records/stuck.jsonl"));
    assertThat(records.finished()).isEqualTo(Path.of("/d/records/finished.jsonl"));
  }
}
