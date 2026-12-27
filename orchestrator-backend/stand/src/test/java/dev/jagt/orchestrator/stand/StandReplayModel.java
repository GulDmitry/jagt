package dev.jagt.orchestrator.stand;

import static dev.jagt.orchestrator.stand.TestScriptBuilder.script;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class StandReplayModel {

  private StandReplayModel() {}

  static StandOutcome drivenOverRecordingOf(JagtEngine jagt, Path dir, String kind)
      throws IOException {
    Path recording = Files.writeString(dir.resolve("kept.jsonl"), "{\"kind\":\"" + kind + "\"}");
    try (var run =
        TestStandRunBuilder.standRun(dir.resolve("base/jagt-stand-41-1"))
            .withReplayed(recording)
            .build(jagt)) {
      Files.writeString(
          run.site().root().resolve("jagt-backend.log"), "{\"message\":\"replay drained\"}\n");
      return run.drive(script().build());
    }
  }
}
