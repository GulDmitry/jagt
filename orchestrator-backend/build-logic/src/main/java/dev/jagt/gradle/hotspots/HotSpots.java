package dev.jagt.gradle.hotspots;

import dev.jagt.gradle.exec.Git;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.gradle.api.GradleException;

/** The main-source classes the fix commits of the last 30 days return to most. */
public final class HotSpots {

  private static final Duration WINDOW = Duration.ofDays(30);
  private static final int TOP = 10;
  private static final String COMMIT_MARK = "\u0001";
  private static final String BODY_END = "\u0002";
  private static final Pattern DEFECT_FAMILY = Pattern.compile("^Defect-family: (.+)$");
  private static final Pattern MAIN_SOURCE =
      Pattern.compile(".*/src/main/java/.*(?<!package-info|module-info)\\.java");

  private final Path root;
  private final Git git;
  private final Instant now;

  public HotSpots(Path root, Git git, Instant now) {
    this.root = root;
    this.git = git;
    this.now = now;
  }

  /** Fails when a class holds more fix commits than the ceiling, or the top count fell below it. */
  public static void enforce(List<Spot> top, int max) {
    int highest = top.isEmpty() ? 0 : top.getFirst().fixes();
    if (highest > max) {
      throw new GradleException(
          top.getFirst().name()
              + " has "
              + highest
              + " fix commits in 30 days, over hotSpots.max "
              + max
              + ": cut it as its own task or record why it stays");
    }
    if (highest < max) {
      throw new GradleException(
          "the top count is "
              + highest
              + ", below hotSpots.max "
              + max
              + ": lower hotSpots.max to "
              + highest);
    }
  }

  public List<Spot> top() {
    return spots()
        .sorted(Comparator.comparingInt(Spot::fixes).reversed().thenComparing(Spot::name))
        .limit(TOP)
        .toList();
  }

  /** The ten classes the fix commits touched in most distinct families. */
  public List<Spot> topByFamilies() {
    return spots()
        .sorted(
            Comparator.comparingInt((Spot spot) -> spot.families().size())
                .reversed()
                .thenComparing(Spot::name))
        .limit(TOP)
        .toList();
  }

  private Stream<Spot> spots() {
    Instant since = now.minus(WINDOW);
    requireHistory(since);
    List<String> log =
        git.lines(
            "-c",
            "core.quotePath=false",
            "log",
            "--no-merges",
            "--since=" + since,
            "--name-only",
            "--format=" + COMMIT_MARK + "%B" + BODY_END);
    Map<String, Integer> fixes = new HashMap<>();
    Map<String, SortedSet<String>> families = new HashMap<>();
    List<String> current = List.of();
    Iterator<String> lines = log.iterator();
    while (lines.hasNext()) {
      String line = lines.next();
      if (line.startsWith(COMMIT_MARK)) {
        current = bodyFamilies(line.substring(COMMIT_MARK.length()), lines);
      } else if (!current.isEmpty()
          && MAIN_SOURCE.matcher(line).matches()
          && Files.isRegularFile(root.resolve(line))) {
        fixes.merge(line, 1, Integer::sum);
        families.computeIfAbsent(line, _ -> new TreeSet<>()).addAll(current);
      }
    }
    return fixes.entrySet().stream()
        .map(entry ->
            new Spot(
                simpleName(entry.getKey()),
                entry.getValue(),
                lines(entry.getKey()),
                families.get(entry.getKey())));
  }

  private void requireHistory(Instant since) {
    if (!git.lines("rev-parse", "--is-shallow-repository").contains("true")) {
      return;
    }
    String stamp = git.lines("log", "--format=%ct").getLast();
    Instant oldest = Instant.ofEpochSecond(Long.parseLong(stamp));
    if (oldest.isAfter(since)) {
      throw new GradleException(
          "the checkout is shallow: its history starts "
              + oldest
              + ", after "
              + since
              + "; fetch the last 30 days (git fetch --shallow-since)");
    }
  }

  private static List<String> bodyFamilies(String subject, Iterator<String> rest) {
    List<String> body = new ArrayList<>(List.of(subject));
    while (!body.getLast().endsWith(BODY_END)) {
      body.add(rest.next());
    }
    return body.stream()
        .map(line -> line.replace(BODY_END, ""))
        .map(DEFECT_FAMILY::matcher)
        .filter(Matcher::matches)
        .flatMap(family -> fixFamilies(family.group(1)).stream())
        .toList();
  }

  private static List<String> fixFamilies(String trailers) {
    return Arrays.stream(trailers.split(","))
        .map(String::strip)
        .filter(family -> !family.isEmpty() && !family.equals("L"))
        .toList();
  }

  private static String simpleName(String path) {
    String file = path.substring(path.lastIndexOf('/') + 1);
    return file.substring(0, file.length() - ".java".length());
  }

  private int lines(String path) {
    try {
      return (int) Files.readString(root.resolve(path)).lines().count();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + path, e);
    }
  }

  /** One class, the fix commits that touched it, its current length and the families they span. */
  public record Spot(String name, int fixes, int lines, SortedSet<String> families) {

    public String line() {
      return name + " " + fixes + " " + lines;
    }

    public Stream<String> familyLines() {
      return families.stream().map(family -> name + " " + family);
    }
  }
}
