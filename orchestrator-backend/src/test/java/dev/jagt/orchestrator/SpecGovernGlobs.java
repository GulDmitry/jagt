package dev.jagt.orchestrator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SpecGovernGlobs {

  private static final Pattern GLOB = Pattern.compile("`([^`]+)`");
  private static final Pattern IGNORED =
      Pattern.compile("(.*/)?(\\.git|build|node_modules|\\.gradle)/.*");
  private static final Path ROOT = Path.of("..");

  private SpecGovernGlobs() {}

  public static List<String> dangling() {
    List<Path> files = treeFiles();
    return DocFiles.specs().stream().flatMap(spec -> danglingIn(spec, files)).toList();
  }

  private static Stream<String> danglingIn(Path spec, List<Path> files) {
    return DocText.requirementTexts(spec).entrySet().stream()
        .flatMap(requirement -> danglingIn(requirement, files))
        .map(found -> spec + " -> " + found);
  }

  private static Stream<String> danglingIn(
      Map.Entry<String, String> requirement, List<Path> files) {
    return requirement
        .getValue()
        .lines()
        .filter(line -> line.startsWith("Governs:"))
        .flatMap(line -> GLOB.matcher(line).results())
        .map(glob -> glob.group(1))
        .filter(glob -> matchesNone(glob, files))
        .map(glob -> requirement.getKey() + " -> " + glob);
  }

  private static boolean matchesNone(String glob, List<Path> files) {
    PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
    return files.stream().noneMatch(matcher::matches);
  }

  private static List<Path> treeFiles() {
    try (Stream<Path> walk = Files.walk(ROOT)) {
      return walk.filter(Files::isRegularFile)
          .map(ROOT::relativize)
          .filter(file -> !IGNORED.matcher(file.toString()).matches())
          .filter(file -> !file.startsWith(".claude/worktrees"))
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk the tree under " + ROOT, e);
    }
  }
}
