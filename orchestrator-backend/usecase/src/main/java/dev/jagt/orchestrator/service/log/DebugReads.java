package dev.jagt.orchestrator.service.log;

import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.commons.io.input.ReversedLinesFileReader;
import org.springframework.stereotype.Service;

/** Reads of jagt's own records and a session's words; nothing here writes. */
@Service
@RequiredArgsConstructor
public class DebugReads {

  static final int MAX_THREAD_CHARS = 200_000;

  private final RecordPaths records;
  private final StateService state;
  private final SessionRoles roles;
  private final ThreadDump threadDump;

  public String stops(int lines) {
    return tail(records.stops(), lines);
  }

  public String threads() {
    return ReadBounds.oldest(threadDump.read(), MAX_THREAD_CHARS);
  }

  public String stopsReviewed(int lines) {
    return tail(records.stopsReviewed(), lines);
  }

  /** Empty where the file does not exist yet. */
  public String tail(Path file, int lines) {
    if (!Files.isRegularFile(file)) {
      return "";
    }
    try (ReversedLinesFileReader reader =
        ReversedLinesFileReader.builder().setPath(file).setCharset(StandardCharsets.UTF_8).get()) {
      return String.join("\n", reader.readLines(lines).reversed());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file.getFileName(), e);
    }
  }

  public String transcript(String taskId, int maxChars) {
    String id = state.canonicalTaskId(taskId);
    TaskState task =
        state.task(id).orElseThrow(() -> new IllegalArgumentException("No task '" + taskId + "'"));
    String worktree = task.placement().worktreePath();
    if (worktree == null) {
      return "";
    }
    return roles.of(task).transcript().conversationTail(Path.of(worktree), maxChars, Set.of())
            instanceof Reading.Read<String>(String tail)
        ? tail
        : "";
  }
}
