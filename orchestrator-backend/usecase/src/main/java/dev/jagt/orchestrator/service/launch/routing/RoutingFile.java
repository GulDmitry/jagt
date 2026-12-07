package dev.jagt.orchestrator.service.launch.routing;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** How routing rules are spelled on disk: one line a rule, its count behind, retired ones dated. */
@Slf4j
@RequiredArgsConstructor
class RoutingFile {

  /**
   * Kept whole in every routing prompt, so the ceiling is what a prompt can carry without drowning
   * the item.
   */
  static final int MAX_RULES = 60;

  static final String SEPARATOR = " -> ";

  private static final String FILE = "routing.md";

  /**
   * What follows a rule on its line: how many items it has placed, which is what decides who goes
   * first.
   */
  private static final String USES = " #";

  private final OrchestratorPaths paths;

  static String keyOf(String rendered) {
    int split = rendered == null ? -1 : rendered.lastIndexOf(SEPARATOR);
    return split < 0 ? "" : rendered.substring(0, split).strip();
  }

  /** The dated lines of rules that stopped being true, oldest first. */
  List<String> retired() {
    return lines().stream().map(String::strip).filter(line -> line.startsWith("# until ")).toList();
  }

  Map<String, Rule> byKey() {
    Map<String, Rule> rules = new LinkedHashMap<>();
    for (String line : lines()) {
      String read = line.strip();
      if (read.isEmpty() || read.startsWith("#")) {
        continue;
      }
      int split = read.lastIndexOf(SEPARATOR);
      if (split < 0) {
        log.atWarn()
            .setMessage("routing rule unreadable")
            .addKeyValue("file", file())
            .addKeyValue("cause", OneLine.clipped("no '" + SEPARATOR.strip() + "' in: " + read))
            .log();
        continue;
      }
      rules.put(read.substring(0, split).strip(), rule(read.substring(split + SEPARATOR.length())));
    }
    return rules;
  }

  /**
   * A line a human wrote by hand carries no count, and starting it at zero is the honest reading.
   */
  private static Rule rule(String tail) {
    int counted = tail.lastIndexOf(USES);
    if (counted < 0) {
      return new Rule(tail.strip(), 0);
    }
    try {
      return new Rule(
          tail.substring(0, counted).strip(),
          Integer.parseInt(tail.substring(counted + USES.length()).strip()));
    } catch (NumberFormatException _) {
      return new Rule(tail.strip(), 0);
    }
  }

  private List<String> lines() {
    Path file = file();
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    try {
      return Files.readAllLines(file, StandardCharsets.UTF_8);
    } catch (IOException unreadable) {
      // Read rather than missing: an install whose memory cannot be opened must not look like one
      // holding none.
      log.atError()
          .setMessage("routing memory unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unreadable.toString())
          .log();
      return List.of();
    }
  }

  void write(Map<String, Rule> rules, List<String> retired) {
    // Least used goes first, and the sort being stable the oldest among equals goes with it: a rule
    // nothing has ever placed is what the ceiling is for, and dropping the one that works weekly
    // because
    // it was written first is the bug this replaces. Only the CHOICE is sorted — the file keeps its
    // order.
    Set<String> dropped =
        rules.entrySet().stream()
            .sorted(Comparator.comparingInt(entry -> entry.getValue().uses()))
            .limit(Math.max(0, rules.size() - MAX_RULES))
            .map(Map.Entry::getKey)
            .collect(Collectors.toSet());
    List<String> kept =
        rules.entrySet().stream()
            .filter(entry -> !dropped.contains(entry.getKey()))
            .map(entry ->
                entry.getKey()
                    + SEPARATOR
                    + entry.getValue().project()
                    + USES
                    + entry.getValue().uses())
            .collect(Collectors.toCollection(ArrayList::new));
    // The history is bounded too: a file nothing ever drops is one nobody opens.
    retired.stream().skip(Math.max(0, retired.size() - MAX_RULES)).forEach(kept::add);
    Path file = file();
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(
          file,
          String.join("\n", kept) + "\n",
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE,
          StandardOpenOption.TRUNCATE_EXISTING);
    } catch (IOException unwritable) {
      log.atError()
          .setMessage("routing memory unwritable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritable.toString())
          .log();
    }
  }

  private Path file() {
    return paths.layout().memory().resolve(FILE);
  }

  /** What a rule has placed, and how often. */
  record Rule(String project, int uses) {}
}
