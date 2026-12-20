package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.TranscriptEntries;
import dev.jagt.orchestrator.adapter.agent.trust.ClaudeConfigDir;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.worktree.FileStamps;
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

  private ClaudeTranscripts() {}

  private static String shortened(String prompt) {
    return prompt.length() <= SAID_CHARS
        ? prompt
        : prompt.substring(0, SAID_CHARS)
            + "… "
            + (prompt.length() - SAID_CHARS)
            + " more characters";
  }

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
  static Optional<Path> newestLog(Path projectsDir, Path sessionDirectory) {
    Path dir = projectsDir.resolve(slug(sessionDirectory));
    if (!Files.isDirectory(dir)) {
      return Optional.empty();
    }
    try (Stream<Path> logs = Files.list(dir)) {
      return logs.filter(log -> log.getFileName().toString().endsWith(SUFFIX))
          .max(Comparator.comparingLong(FileStamps::modified));
    } catch (IOException | UncheckedIOException _) {
      return Optional.empty();
    }
  }

  static long lastEntryMillis(Path projectsDir, Path sessionDirectory) {
    Path dir = projectsDir.resolve(slug(sessionDirectory));
    // A session that wrote nothing yet, and a name this did not reconstruct, are both simply no
    // sign.
    if (!Files.isDirectory(dir)) {
      return 0;
    }
    try (Stream<Path> logs = Files.list(dir)) {
      return logs.filter(log -> log.getFileName().toString().endsWith(SUFFIX))
          .filter(ClaudeTranscripts::interactive)
          .mapToLong(FileStamps::modified)
          .max()
          .orElse(0);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("session record unreadable")
          .addKeyValue("dir", dir)
          .addKeyValue("cause", e.toString())
          .log();
      return 0;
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
  static Optional<List<String>> humanSaid(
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
              said.addLast(shortened(typed.get()));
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
      return Optional.of(kept);
    } catch (IOException | UncheckedIOException | JacksonException unreadable) {
      log.atError()
          .setMessage("human words unreadable")
          .addKeyValue("dir", dir)
          .addKeyValue("cause", unreadable.toString())
          .log();
      return Optional.empty();
    }
  }

  /** A record that cannot be read answers no: a human is never assumed from a failed read. */
  static boolean humanExchangeOpen(
      Path projectsDir, Path sessionDirectory, Set<String> typedByJagt) {
    Optional<Path> newest = newestLog(projectsDir, sessionDirectory);
    if (newest.isEmpty()) {
      return false;
    }
    try (Stream<String> lines = Files.lines(newest.get())) {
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
      return open;
    } catch (IOException | UncheckedIOException | JacksonException unreadable) {
      log.atWarn()
          .setMessage("session record unreadable")
          .addKeyValue("path", newest.get())
          .addKeyValue("cause", unreadable.toString())
          .log();
      return false;
    }
  }

  /**
   * The newest conversation's last human prompts and model text, oldest first; the oldest is cut to
   * fit.
   */
  static Optional<String> tail(
      Path projectsDir, Path sessionDirectory, int maxChars, Set<String> typedByJagt) {
    Optional<Path> newest = newestLog(projectsDir, sessionDirectory);
    if (newest.isEmpty()) {
      return Optional.empty();
    }
    List<String> said = new ArrayList<>();
    try (Stream<String> lines = Files.lines(newest.get())) {
      lines.forEach(line -> TranscriptEntries.spoken(line, typedByJagt).ifPresent(said::add));
    } catch (IOException | UncheckedIOException | JacksonException unreadable) {
      log.atWarn()
          .setMessage("conversation unreadable")
          .addKeyValue("path", newest.get())
          .addKeyValue("cause", unreadable.toString())
          .log();
      return Optional.empty();
    }
    Deque<String> kept = new ArrayDeque<>();
    int left = maxChars;
    for (int at = said.size() - 1; at >= 0 && left > 0; at--) {
      String entry = said.get(at);
      String fitted = entry.length() > left ? entry.substring(entry.length() - left) : entry;
      kept.addFirst(fitted);
      left -= fitted.length() + 1;
    }
    return kept.isEmpty() ? Optional.empty() : Optional.of(String.join("\n", kept));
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
