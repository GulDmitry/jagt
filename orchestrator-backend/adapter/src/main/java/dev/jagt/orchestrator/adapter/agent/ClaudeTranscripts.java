package dev.jagt.orchestrator.adapter.agent;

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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * One file per session, in a directory named after the directory the session runs in; the newest is
 * the session still going. That name is DERIVED, not read anywhere — every character outside {@code
 * [A-Za-z0-9-]} becomes a dash — and a name this does not reconstruct answers 0.
 */
@Slf4j
final class ClaudeTranscripts {

  private static final String TEXT_BLOCK = "text";
  private static final String SUFFIX = ".jsonl";
  private static final String ENTRYPOINT = "\"entrypoint\":";
  private static final JsonMapper JSON = new JsonMapper();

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
      List<String> said = new ArrayList<>();
      for (Path log :
          logs.filter(log -> log.getFileName().toString().endsWith(SUFFIX))
              .sorted(Comparator.comparingLong(FileStamps::modified))
              .toList()) {
        for (String line : Files.readAllLines(log)) {
          typed(line)
              .map(text -> cut(text, typedByJagt))
              .filter(text -> !text.isEmpty())
              .ifPresent(said::add);
        }
      }
      return Optional.of(said);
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
        Optional<String> prompt = typed(line).map(text -> cut(text, typedByJagt));
        if (prompt.isPresent()) {
          open = !prompt.get().isEmpty();
        } else if (endsTurn(line)) {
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

  private static boolean endsTurn(String line) {
    if (!line.contains("end_turn") && !line.contains("turn_duration")) {
      return false;
    }
    JsonNode entry = JSON.readTree(line);
    String type = entry.path("type").asString("");
    return ("assistant".equals(type)
            && "end_turn".equals(entry.path("message").path("stop_reason").asString("")))
        || ("system".equals(type) && "turn_duration".equals(entry.path("subtype").asString("")));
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
      lines.forEach(line -> spoken(line, typedByJagt).ifPresent(said::add));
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

  private static Optional<String> spoken(String line, Set<String> typedByJagt) {
    Optional<String> human = typed(line);
    if (human.isPresent()) {
      return human
          .map(text -> cut(text, typedByJagt))
          .filter(text -> !text.isEmpty())
          .map(text -> "human: " + oneLine(text));
    }
    if (!line.contains("\"assistant\"")) {
      return Optional.empty();
    }
    try {
      JsonNode entry = JSON.readTree(line);
      if (!"assistant".equals(entry.path("type").asString(""))) {
        return Optional.empty();
      }
      StringBuilder text = new StringBuilder();
      entry
          .path("message")
          .path("content")
          .forEach(block -> {
            if (TEXT_BLOCK.equals(block.path("type").asString(""))) {
              text.append(block.path("text").asString(""));
            }
          });
      return text.toString().isBlank()
          ? Optional.empty()
          : Optional.of("assistant: " + oneLine(text.toString()));
    } catch (JacksonException _) {
      return Optional.empty();
    }
  }

  private static String oneLine(String text) {
    return text.strip().replaceAll("\\s*\\R\\s*", " / ");
  }

  private static Optional<String> typed(String line) {
    if (!line.contains("\"human\"")) {
      return Optional.empty();
    }
    JsonNode entry;
    try {
      entry = JSON.readTree(line);
    } catch (JacksonException _) {
      return Optional.empty();
    }
    if (!"cli".equals(entry.path("entrypoint").asString(""))) {
      return Optional.empty();
    }
    String type = entry.path("type").asString("");
    if ("user".equals(type) && byHuman(entry)) {
      return Optional.of(text(entry.path("message").path("content")));
    }
    return queuedPrompt(entry, type);
  }

  private static Optional<String> queuedPrompt(JsonNode entry, String type) {
    JsonNode queued = entry.path("attachment");
    if ("attachment".equals(type)
        && "queued_command".equals(queued.path("type").asString(""))
        && "prompt".equals(queued.path("commandMode").asString(""))
        && byHuman(queued)) {
      return Optional.of(text(queued.path("prompt")));
    }
    return Optional.empty();
  }

  private static boolean byHuman(JsonNode entry) {
    return "human".equals(entry.path("origin").path("kind").asString(""));
  }

  private static String text(JsonNode content) {
    if (content.isString()) {
      return content.asString();
    }
    StringBuilder text = new StringBuilder();
    content.forEach(block -> text.append(block.path("text").asString("")));
    return text.toString();
  }

  private static String cut(String text, Set<String> typedByJagt) {
    String left = text;
    for (String line : typedByJagt) {
      left = line == null || line.isEmpty() ? left : left.replace(line, "");
    }
    return left.strip();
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
