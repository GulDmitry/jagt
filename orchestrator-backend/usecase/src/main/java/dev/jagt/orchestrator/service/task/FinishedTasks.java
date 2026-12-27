package dev.jagt.orchestrator.service.task;

import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.text.FileSnapshot;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * One line per retired task, beside `state.json`. Append-only and never read back by jagt to decide
 * anything, so a line that cannot be written is logged rather than thrown: losing a measurement
 * must not refuse a `done`. Past {@link #MAX_BYTES} its older half is packed beside it, and every
 * reader sees the newer half alone. The parsed list is kept until the file changes.
 */
@Service
@Slf4j
public class FinishedTasks {

  /**
   * Roughly ten thousand records; read as one list by the `finished` report, so it is held in
   * memory.
   */
  static final long MAX_BYTES = 10L * 1024 * 1024;

  private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyMMdd-HHmmss");

  private final ObjectMapper mapper;
  private final StateService stateService;
  private final Verdicts verdicts;
  private final Clock clock;
  private final Path file;
  private final FileSnapshot<List<FinishedTask>> newestFirst = new FileSnapshot<>();

  public FinishedTasks(
      ObjectMapper mapper,
      StateService stateService,
      RecordPaths records,
      Verdicts verdicts,
      Clock clock) {
    this.mapper = mapper;
    this.stateService = stateService;
    this.verdicts = verdicts;
    this.clock = clock;
    this.file = records.finished();
  }

  /**
   * The record of a task, built but not written: `done` names the archived transcripts in it, then
   * {@link #append}s it. Called while the task still exists: after retirement there is nothing left
   * to record. The reviewer's verdict is read HERE, from a worktree about to go — the kept
   * artifacts are for a human and nothing parses them, so a verdict nobody put in this record could
   * never be compared with what happened next.
   */
  public Optional<FinishedTask> compose(String taskId) {
    return stateService
        .task(taskId)
        .map(task ->
            FinishedTask.of(taskId, task, clock.millis(), verdicts.said(task).orElse(null)));
  }

  /**
   * Newest first. A line written by an older jagt that no longer parses is skipped, never fatal.
   */
  public List<FinishedTask> all() {
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    try {
      return newestFirst.read(file, this::readNewestFirst);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("finished log unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .log();
      return List.of();
    }
  }

  private List<FinishedTask> readNewestFirst(Path path) throws IOException {
    return Files.readAllLines(path, StandardCharsets.UTF_8).reversed().stream()
        .filter(line -> !line.isBlank())
        .map(this::parse)
        .filter(Objects::nonNull)
        .toList();
  }

  private @Nullable FinishedTask parse(String line) {
    try {
      return mapper.readValue(line, FinishedTask.class);
    } catch (JacksonException e) {
      log.atWarn()
          .setMessage("finished entry unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .log();
      return null;
    }
  }

  public synchronized void append(FinishedTask finished) {
    Writing kept;
    try {
      kept = KeptRecords.append(file, mapper.writeValueAsString(finished) + "\n");
    } catch (JacksonException e) {
      kept = new Writing.Unwritten(e.toString());
    }
    if (kept instanceof Writing.Unwritten(String cause)) {
      log.atWarn()
          .setMessage("finished entry not recorded")
          .addKeyValue("task", finished.identity().id())
          .addKeyValue("cause", cause)
          .log();
      return;
    }
    try {
      if (Files.size(file) > MAX_BYTES) {
        packOlderHalf();
      }
    } catch (IOException | UncheckedIOException e) {
      log.atWarn()
          .setMessage("finished log not packed")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "it keeps growing until the next done")
          .log();
    }
  }

  /** The files {@link #packOlderHalf} wrote, oldest first. */
  public List<Path> archives() {
    try (Stream<Path> siblings = Files.list(file.getParent())) {
      return siblings
          .filter(path -> path.getFileName().toString().matches("finished-.*\\.jsonl\\.gz"))
          .sorted()
          .toList();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("finished archives unlisted")
          .addKeyValue("directory", file.getParent())
          .addKeyValue("cause", e.toString())
          .log();
      return List.of();
    }
  }

  /**
   * The newer half stays, so whatever asks whether an item was already finished still sees the
   * recent ones.
   */
  private void packOlderHalf() throws IOException {
    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    int kept = lines.size() / 2;
    Path archive =
        file.resolveSibling("finished-" + LocalDateTime.now(clock).format(STAMP) + ".jsonl.gz");
    ByteArrayOutputStream packed = new ByteArrayOutputStream();
    try (Writer out =
        new OutputStreamWriter(new GZIPOutputStream(packed), StandardCharsets.UTF_8)) {
      out.write(String.join("\n", lines.subList(0, lines.size() - kept)) + "\n");
    }
    KeptRecords.write(archive, packed.toByteArray()).orThrow("cannot write " + archive);
    KeptRecords.write(
            file,
            lines.subList(lines.size() - kept, lines.size()).stream()
                .map(line -> line + "\n")
                .collect(Collectors.joining())
                .getBytes(StandardCharsets.UTF_8))
        .orThrow("cannot write " + file);
    log.atInfo()
        .setMessage("finished log packed")
        .addKeyValue("archive", archive)
        .addKeyValue("packed", lines.size() - kept)
        .addKeyValue("kept", kept)
        .log();
  }
}
