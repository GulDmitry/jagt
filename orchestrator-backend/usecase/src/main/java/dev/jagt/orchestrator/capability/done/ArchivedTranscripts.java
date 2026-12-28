package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.log.KeptRecords;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Copies a finished task's session logs into its snapshot, so they outlive the agent's own store. A
 * log that is missing, unreadable or past the per-file ceiling stays where it was, and its path
 * stays in the record.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ArchivedTranscripts {

  private static final String FOLDER = "transcripts";

  private final ConfigService config;

  /**
   * The paths the record should hold: the copy where one was made, else the original. Nothing is
   * copied while {@code archive.retentionDays} is unset.
   */
  public List<String> into(Path snapshot, List<String> transcripts) {
    if (!config.load().archive().retains()) {
      return transcripts;
    }
    List<String> held = new ArrayList<>();
    for (int i = 0; i < transcripts.size(); i++) {
      held.add(copy(snapshot, i + 1, transcripts.get(i)));
    }
    return held;
  }

  private String copy(Path snapshot, int number, String original) {
    Path source = Path.of(original);
    try {
      if (!Files.isRegularFile(source)) {
        return original;
      }
      Path folder = Files.createDirectories(snapshot.resolve(FOLDER));
      String name = "%02d-%s".formatted(number, source.getFileName());
      long bytes = Files.size(source);
      if (bytes > FinishedArtifacts.MAX_FILE_BYTES) {
        KeptRecords.write(
                folder.resolve(name + ".not-kept"),
                "%s was %d bytes, past the %d kept"
                    .formatted(source.getFileName(), bytes, FinishedArtifacts.MAX_FILE_BYTES))
            .orThrow("cannot write the not-kept note of " + name);
        return original;
      }
      Path copied = folder.resolve(name);
      Files.copy(source, copied, StandardCopyOption.REPLACE_EXISTING);
      return copied.toString();
    } catch (IOException | UncheckedIOException e) {
      log.atWarn()
          .setMessage("transcript not archived")
          .addKeyValue("path", original)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the record keeps the original path")
          .log();
      return original;
    }
  }
}
