package dev.jagt.orchestrator;

import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class RulePointers {

  private RulePointers() {}

  static List<String> pointerGlobs(Path pointer) {
    return DocFiles.read(pointer)
        .lines()
        .map(line -> Pattern.compile("^\\s+- \"(.+)\"$").matcher(line))
        .filter(Matcher::matches)
        .map(found -> found.group(1))
        .toList();
  }

  static List<String> foreignSpecLinks(Path pointer) {
    String own = pointer.getFileName().toString().replaceFirst("\\.md$", "");
    return Pattern.compile("openspec/specs/([a-z-]+)/spec\\.md")
        .matcher(DocFiles.read(pointer))
        .results()
        .map(link -> link.group(1))
        .filter(spec -> !spec.equals(own))
        .map(spec -> pointer.getFileName() + " -> " + spec)
        .toList();
  }

  static boolean matchesAnyFile(String glob, List<String> files) {
    var matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
    return files.stream()
        .anyMatch(file -> matcher.matches(Path.of(file)) || matcher.matches(Path.of("/" + file)));
  }

  static List<String> specsWithoutPointer(Path exemptList) {
    List<String> exempt =
        DocFiles.read(exemptList).lines().map(line -> line.replaceFirst(":.*", "")).toList();
    List<String> pointers = DocFiles.namesIn(Path.of("../.claude/rules"));
    return DocFiles.specDirectories().stream()
        .filter(spec -> !pointers.contains(spec + ".md"))
        .filter(spec -> !exempt.contains(spec))
        .toList();
  }
}
