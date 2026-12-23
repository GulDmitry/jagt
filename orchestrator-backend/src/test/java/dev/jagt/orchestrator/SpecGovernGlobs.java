package dev.jagt.orchestrator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SpecGovernGlobs {

  private static final Pattern GLOB = Pattern.compile("`([^`]+)`");
  private static final Pattern INDEX_ROW = Pattern.compile("\\| (\\S+) \\| `([^`]+)` \\|");
  private static final Pattern MAIN =
      Pattern.compile("(.*/src/main/java/.*\\.java|board/(?!vendor/).*|roles/.*|scripts/.*)");
  private static final Path INDEX = Path.of("../openspec/specs/governs.md");

  private SpecGovernGlobs() {}

  public static List<String> dangling() {
    List<Path> files = treeFiles();
    return governed().stream()
        .filter(governed -> matchesNone(governed.glob(), files))
        .map(governed -> governed.origin() + " -> " + governed.glob())
        .toList();
  }

  public static long ungovernedMainFiles() {
    List<PathMatcher> matchers =
        governed().stream()
            .map(governed -> FileSystems.getDefault().getPathMatcher("glob:" + governed.glob()))
            .toList();
    return treeFiles().stream()
        .filter(file -> MAIN.matcher(file.toString()).matches())
        .filter(file -> matchers.stream().noneMatch(matcher -> matcher.matches(file)))
        .count();
  }

  private static List<Governed> governed() {
    return Stream.concat(
            DocFiles.specs().stream().flatMap(SpecGovernGlobs::inRequirements), inIndex())
        .toList();
  }

  private static Stream<Governed> inRequirements(Path spec) {
    return DocText.requirementTexts(spec).entrySet().stream()
        .flatMap(requirement -> inRequirement(spec, requirement));
  }

  private static Stream<Governed> inRequirement(Path spec, Map.Entry<String, String> requirement) {
    return requirement
        .getValue()
        .lines()
        .filter(line -> line.startsWith("Governs:"))
        .flatMap(line -> GLOB.matcher(line).results())
        .map(glob -> new Governed(spec + " -> " + requirement.getKey(), glob.group(1)));
  }

  private static Stream<Governed> inIndex() {
    try {
      return Files.readAllLines(INDEX).stream()
          .map(INDEX_ROW::matcher)
          .filter(Matcher::matches)
          .map(row -> new Governed(INDEX + " -> " + row.group(1), row.group(2)));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + INDEX, e);
    }
  }

  private static boolean matchesNone(String glob, List<Path> files) {
    PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
    return files.stream().noneMatch(matcher::matches);
  }

  private static List<Path> treeFiles() {
    return DocFiles.trackedFiles().stream().map(Path::of).toList();
  }

  private record Governed(String origin, String glob) {}
}
