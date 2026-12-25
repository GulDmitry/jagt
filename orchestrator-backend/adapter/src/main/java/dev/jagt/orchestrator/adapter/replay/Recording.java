package dev.jagt.orchestrator.adapter.replay;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** A run's recording, and whether replaying it has already left what it recorded. */
@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "replay")
@Slf4j
public class Recording {

  private static final ObjectMapper JSON = JsonMapper.builder().build();

  private final List<RecordingLine> lines;
  private final AtomicBoolean diverged = new AtomicBoolean();
  private final AtomicBoolean drained = new AtomicBoolean();

  public Recording(Source source) {
    String file = source.file();
    if (file == null) {
      throw new IllegalStateException("orchestrator.replay.file is not set");
    }
    lines = read(Path.of(file));
  }

  public static List<RecordingLine> read(Path file) {
    try {
      return Files.readAllLines(file).stream()
          .filter(line -> !line.isBlank())
          .map(line -> JSON.readValue(line, RecordingLine.class))
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read the recording " + file, e);
    }
  }

  public static void write(Path file, List<RecordingLine> lines) {
    try {
      Files.writeString(
          file,
          lines.stream()
              .map(line -> JSON.writerFor(RecordingLine.class).writeValueAsString(line))
              .collect(Collectors.joining("\n", "", "\n")));
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write the recording " + file, e);
    }
  }

  public List<RecordingLine> lines() {
    return lines;
  }

  public boolean diverged() {
    return diverged.get();
  }

  public boolean drained() {
    return drained.get();
  }

  /** Says once that every recorded move was made, and never after a divergence. */
  public void drain() {
    if (!diverged.get() && drained.compareAndSet(false, true)) {
      log.atInfo().setMessage("replay drained").log();
    }
  }

  /** The first divergence ends the replay; a later one only follows from it. */
  public void diverge(String task, String step, String cause) {
    if (diverged.compareAndSet(false, true)) {
      log.atError()
          .setMessage("replay diverged")
          .addKeyValue("task", task)
          .addKeyValue("step", step)
          .addKeyValue("cause", cause)
          .log();
    }
  }

  /** The recording to replay. */
  @ConfigurationProperties(prefix = "orchestrator.replay")
  public record Source(@Nullable String file) {}
}
