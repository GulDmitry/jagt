package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.TranscriptEntries;
import dev.jagt.orchestrator.adapter.agent.log.ConversationTail;
import dev.jagt.orchestrator.adapter.agent.trust.ClaudeConfigDir;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.service.worktree.FileStamps;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

/**
 * One file per session, in a directory named after the directory the session runs in; the newest is
 * the session still going. That name is DERIVED, not read anywhere — every character outside {@code
 * [A-Za-z0-9-]} becomes a dash — and a name this does not reconstruct answers 0.
 */
@Slf4j
final class ClaudeTranscripts {

  private static final String SUFFIX = ".jsonl";
  private static final String ENTRYPOINT = "\"entrypoint\":";

  /** Newest prompts quoted; a long task keeps the call's cost flat. */
  static final int SAID_KEPT = 50;

  static final int SAID_CHARS = 2_000;

  /**
   * The most of a log's end one conversation read goes through; a long task keeps its heap flat.
   */
  static final int TAIL_BYTES = 4 * 1024 * 1024;

  private ClaudeTranscripts() {}

  /**
   * Relocating the whole directory is supported, so a human who did must not silently lose the
   * answer.
   */
  static Path projectsDir(HostMachine host) {
    return ClaudeConfigDir.of(host.env(ClaudeConfigDir.VARIABLE), host.home().resolve(".claude"))
        .resolve("projects");
  }

  /**
   * The log this session is appending to — the newest in its directory — or empty where it keeps
   * none.
   */
  static Reading<Path> newestLog(Path projectsDir, Path sessionDirectory) {
    Path dir = projectsDir.resolve(slug(sessionDirectory));
    if (!Files.isDirectory(dir)) {
      return new Reading.Gone<>();
    }
    try (Stream<Path> logs = Files.list(dir)) {
      return logs.filter(log -> log.getFileName().toString().endsWith(SUFFIX))
          .max(Comparator.comparingLong(FileStamps::modified))
          .<Reading<Path>>map(Reading.Read::new)
          .orElseGet(Reading.Gone::new);
    } catch (IOException | UncheckedIOException failed) {
      log.atWarn()
          .setMessage("session log search failed")
          .addKeyValue("path", dir)
          .addKeyValue("cause", failed.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }

  static Reading<Long> lastEntryMillis(Path projectsDir, Path sessionDirectory) {
    Path dir = projectsDir.resolve(slug(sessionDirectory));
    // A session that wrote nothing yet, and a name this did not reconstruct, are both simply no
    // sign.
    if (!Files.isDirectory(dir)) {
      return new Reading.Read<>(0L);
    }
    try (Stream<Path> logs = Files.list(dir)) {
      return new Reading.Read<>(
          logs.filter(log -> log.getFileName().toString().endsWith(SUFFIX))
              .filter(ClaudeTranscripts::interactive)
              .mapToLong(FileStamps::modified)
              .max()
              .orElse(0));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("session record unreadable")
          .addKeyValue("dir", dir)
          .addKeyValue("cause", e.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }

  /** Headless runs share the directory, and their activity is no sign of the session's. */
  private static boolean interactive(Path log) {
    try (Stream<String> lines = Files.lines(log)) {
      return lines
          .filter(line -> line.contains(ENTRYPOINT))
          .findFirst()
          .filter(line -> line.contains(ENTRYPOINT + "\"cli\""))
          .isPresent();
    } catch (IOException | UncheckedIOException _) {
      return false;
    }
  }

  /**
   * Headless runs share the directory; only the interactive CLI's human-origin entries are the
   * human's, and a line typed into the window while they composed arrives glued to their words, so
   * it is cut out rather than dropped.
   */
  static Reading<List<String>> humanSaid(
      Path projectsDir, Path sessionDirectory, Set<String> typedByJagt) {
    Path dir = projectsDir.resolve(slug(sessionDirectory));
    try (Stream<Path> logs = Files.list(dir)) {
      Deque<String> said = new ArrayDeque<>();
      long total = 0;
      for (Path log :
          logs.filter(log -> log.getFileName().toString().endsWith(SUFFIX))
              .sorted(Comparator.comparingLong(FileStamps::modified))
              .toList()) {
        try (Stream<String> lines = Files.lines(log)) {
          for (String line : (Iterable<String>) lines::iterator) {
            Optional<String> typed =
                TranscriptEntries.typed(line)
                    .map(text -> TranscriptEntries.cut(text, typedByJagt))
                    .filter(text -> !text.isEmpty());
            if (typed.isPresent()) {
              total++;
              said.addLast(ReadBounds.oldest(typed.get(), SAID_CHARS));
              if (said.size() > SAID_KEPT) {
                said.removeFirst();
              }
            }
          }
        }
      }
      List<String> kept = new ArrayList<>(said);
      if (total > said.size()) {
        kept.addFirst((total - said.size()) + " older of " + total + " prompts folded");
      }
      return new Reading.Read<>(kept);
    } catch (IOException | UncheckedIOException | JacksonException unreadable) {
      log.atError()
          .setMessage("human words unreadable")
          .addKeyValue("dir", dir)
          .addKeyValue("cause", unreadable.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }

  /** A record that cannot be read answers unreadable: a human is never assumed from it. */
  static Reading<Boolean> humanExchangeOpen(
      Path projectsDir, Path sessionDirectory, Set<String> typedByJagt) {
    return newestLog(projectsDir, sessionDirectory)
        .then(newest -> exchangeOpenIn(newest, typedByJagt));
  }

  private static Reading<Boolean> exchangeOpenIn(Path newest, Set<String> typedByJagt) {
    try (Stream<String> lines = Files.lines(newest)) {
      boolean open = false;
      for (String line : (Iterable<String>) lines::iterator) {
        Optional<String> prompt =
            TranscriptEntries.typed(line).map(text -> TranscriptEntries.cut(text, typedByJagt));
        if (prompt.isPresent()) {
          open = !prompt.get().isEmpty();
        } else if (TranscriptEntries.endsTurn(line)) {
          open = false;
        }
      }
      return new Reading.Read<>(open);
    } catch (IOException | UncheckedIOException | JacksonException unreadable) {
      log.atWarn()
          .setMessage("session record unreadable")
          .addKeyValue("path", newest)
          .addKeyValue("cause", unreadable.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }

  /**
   * The newest conversation's last human prompts and model text, oldest first; the oldest is cut to
   * fit.
   */
  static Reading<String> tail(
      Path projectsDir, Path sessionDirectory, int maxChars, Set<String> typedByJagt) {
    return newestLog(projectsDir, sessionDirectory)
        .then(newest -> ConversationTail.of(newest, maxChars, typedByJagt));
  }

  /**
   * The PHYSICAL path is what the name is built from, so a worktree under a symlink still finds its
   * logs.
   */
  static String slug(Path sessionDirectory) {
    return physical(sessionDirectory).toString().replaceAll("[^A-Za-z0-9-]", "-");
  }

  private static Path physical(Path directory) {
    try {
      return directory.toRealPath();
    } catch (IOException _) {
      return directory.toAbsolutePath().normalize();
    }
  }
}
