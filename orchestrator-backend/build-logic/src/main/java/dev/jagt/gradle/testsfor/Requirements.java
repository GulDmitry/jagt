package dev.jagt.gradle.testsfor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

record Requirements(Path specs) {

  private static final String HEADING = "### Requirement: ";
  private static final Pattern GLOB = Pattern.compile("`([^`]+)`");

  List<String> governing(List<String> paths) {
    if (!Files.isDirectory(specs)) {
      return List.of();
    }
    TreeSet<String> anchors = new TreeSet<>();
    try (Stream<Path> dirs = Files.list(specs)) {
      dirs.map(dir -> dir.resolve("spec.md"))
          .filter(Files::isRegularFile)
          .forEach(spec -> addAnchors(spec, paths, anchors));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list the specs in " + specs + " for " + paths, e);
    }
    return List.copyOf(anchors);
  }

  private void addAnchors(Path spec, List<String> paths, TreeSet<String> anchors) {
    String title = null;
    for (String line : lines(spec)) {
      if (line.startsWith(HEADING)) {
        title = line.substring(HEADING.length()).trim();
      } else if (title != null && line.startsWith("Governs:") && governs(line, paths)) {
        anchors.add(
            "openspec/specs/" + spec.getParent().getFileName() + "/spec.md#" + title);
      }
    }
  }

  private static boolean governs(String line, List<String> paths) {
    return GLOB.matcher(line).results().anyMatch(glob -> Globs.matchesAny(glob.group(1), paths));
  }

  private static List<String> lines(Path file) {
    try {
      return Files.readAllLines(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
