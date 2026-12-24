package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Where each source was last read and when the role last ran, one file; a missing one is zero. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RefineCursors {

  private final ObjectMapper mapper;
  private final Layout layout;

  Cursors load() {
    Path file = file();
    if (!Files.isRegularFile(file)) {
      return new Cursors(0, Map.of());
    }
    try {
      return mapper.readValue(Files.readString(file, StandardCharsets.UTF_8), Cursors.class);
    } catch (IOException | JacksonException unread) {
      log.atWarn()
          .setMessage("refine cursors unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unread.toString())
          .addKeyValue("effect", "every source is read from the start")
          .log();
      return new Cursors(0, Map.of());
    }
  }

  void save(Cursors cursors) {
    Path file = file();
    try {
      Files.createDirectories(file.getParent());
      AtomicFiles.write(file, mapper.writeValueAsString(cursors));
    } catch (IOException | JacksonException unwritten) {
      log.atWarn()
          .setMessage("refine cursors not saved")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritten.toString())
          .addKeyValue("effect", "the next run reads the same items again")
          .log();
    }
  }

  private Path file() {
    return layout.data().resolve("refine").resolve("cursors.json");
  }

  record Cursors(long lastRun, Map<String, Long> sources) {

    long of(String source) {
      return sources.getOrDefault(source, 0L);
    }

    Cursors moved(String source, long to) {
      Map<String, Long> next = new HashMap<>(sources);
      next.put(source, to);
      return new Cursors(lastRun, Map.copyOf(next));
    }

    Cursors ran(long ranAt) {
      return new Cursors(ranAt, sources);
    }
  }
}
