package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.SnapshotName;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * One snapshot per `done`, copied beside `state.json` before its worktree goes: the task's
 * documents, its session logs where `archive.retentionDays` is set, and its `finished.json`, in a
 * directory named to the second so a reopened task keeps every snapshot. {@link ArchiveTrimming}
 * holds the store to its byte budget.
 *
 * <p>Never read back — a record for a human's final review, so old directories stay as written and
 * nothing parses them. The day code reads one this changes, and a stamp comes before the first
 * reader.
 *
 * <p>Best-effort like the finished log: losing a copy must not refuse a `done`.
 */
@Service
@Slf4j
public class FinishedArtifacts {

  /** A document this big is a runaway write, not a plan somebody will read. */
  static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

  private final StateService stateService;
  private final Path store;
  private final Clock clock;
  private final ObjectMapper mapper;
  private final ArchivedTranscripts transcripts;
  private final ArchiveTrimming trimming;

  public FinishedArtifacts(
      StateService stateService,
      Layout layout,
      Clock clock,
      ObjectMapper mapper,
      ArchivedTranscripts transcripts,
      ArchiveTrimming trimming) {
    this.stateService = stateService;
    this.clock = clock;
    this.mapper = mapper;
    this.transcripts = transcripts;
    this.trimming = trimming;
    this.store = layout.archive();
  }

  /**
   * Called while the worktree still exists: after retirement there is nothing left to copy. The
   * snapshot, where one was kept.
   */
  public Optional<Kept> keep(FinishedTask finished) {
    return stateService
        .task(finished.identity().id())
        .flatMap(task -> copy(finished, Path.of(task.placement().worktreePath())));
  }

  private Optional<Kept> copy(FinishedTask finished, Path worktree) {
    Path into =
        store.resolve(
            SnapshotName.of(LocalDateTime.now(clock), TaskName.slug(finished.identity().id())));
    FinishedTask archived = finished;
    boolean kept = false;
    try {
      Files.createDirectories(into);
      for (String name : Artifact.fileNames()) {
        copyArtifact(worktree.resolve(name), into, name);
      }
      for (String name : expanded(worktree)) {
        Files.createDirectories(into.resolve(name).getParent());
        copyArtifact(worktree.resolve(name), into, name);
      }
      archived = finished.withTranscripts(transcripts.into(into, finished.transcripts()));
      Files.writeString(
          into.resolve("finished.json"),
          mapper.writerWithDefaultPrettyPrinter().writeValueAsString(archived),
          StandardCharsets.UTF_8);
      kept = true;
    } catch (IOException | UncheckedIOException | JacksonException e) {
      log.atWarn()
          .setMessage("finished artifacts not kept")
          .addKeyValue("task", finished.identity().id())
          .addKeyValue("cause", e.toString())
          .log();
    }
    trimming.trim(into);
    return kept ? Optional.of(new Kept(into, archived)) : Optional.empty();
  }

  private static List<String> expanded(Path worktree) throws IOException {
    List<String> found = new ArrayList<>();
    for (String pattern : Artifact.expandable()) {
      if (pattern.endsWith("/")) {
        Path folder = worktree.resolve(pattern);
        if (Files.isDirectory(folder)) {
          try (Stream<Path> walk = Files.walk(folder)) {
            walk.filter(Files::isRegularFile)
                .forEach(file -> found.add(worktree.relativize(file).toString()));
          }
        }
      } else {
        try (DirectoryStream<Path> top = Files.newDirectoryStream(worktree, pattern)) {
          for (Path file : top) {
            found.add(worktree.relativize(file).toString());
          }
        }
      }
    }
    return found;
  }

  private void copyArtifact(Path artifact, Path into, String name) throws IOException {
    if (!Files.isRegularFile(artifact)) {
      return;
    }
    long bytes = Files.size(artifact);
    if (bytes > MAX_FILE_BYTES) {
      Files.writeString(
          into.resolve(name + ".not-kept"),
          "%s was %d bytes, past the %d kept".formatted(name, bytes, MAX_FILE_BYTES),
          StandardCharsets.UTF_8);
    } else {
      Files.copy(artifact, into.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }
  }

  /** The snapshot, and the record as it stands in it: its transcripts name the archived copies. */
  public record Kept(Path snapshot, FinishedTask record) {}
}
