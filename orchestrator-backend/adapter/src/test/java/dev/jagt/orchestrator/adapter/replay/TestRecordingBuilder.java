package dev.jagt.orchestrator.adapter.replay;

import java.nio.file.Path;
import lombok.With;

@With
public record TestRecordingBuilder(Path file) {

  public static TestRecordingBuilder recording() {
    return new TestRecordingBuilder(Path.of("recording.jsonl"));
  }

  public Recording build() {
    return new Recording(new Recording.Source(file.toString()));
  }
}
