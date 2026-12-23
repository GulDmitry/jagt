package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SpecGovernsTest {

  private static final Pattern GLOB = Pattern.compile("`([^`]+)`");

  @Test
  void everyGlobARequirementGovernsMatchesAFileOfTheTree() throws IOException {
    Path root = Path.of("..");
    List<String> files;
    try (Stream<Path> walk = Files.walk(root)) {
      files =
          walk.filter(Files::isRegularFile)
              .map(file -> root.relativize(file).toString())
              .filter(file -> !file.matches("(.*/)?(\\.git|build|node_modules|\\.gradle)/.*"))
              .filter(file -> !file.startsWith(".claude/worktrees/"))
              .toList();
    }

    List<String> dangling =
        DocFiles.specs().stream()
            .flatMap(spec ->
                DocText.requirementTexts(spec).entrySet().stream()
                    .flatMap(requirement ->
                        requirement
                            .getValue()
                            .lines()
                            .filter(line -> line.startsWith("Governs:"))
                            .flatMap(line -> GLOB.matcher(line).results())
                            .map(glob -> glob.group(1))
                            .filter(glob -> {
                              PathMatcher matcher =
                                  FileSystems.getDefault().getPathMatcher("glob:" + glob);
                              return files.stream()
                                  .noneMatch(file -> matcher.matches(Path.of(file)));
                            })
                            .map(glob -> spec + " -> " + requirement.getKey() + " -> " + glob)))
            .toList();

    assertThat(dangling).isEmpty();
  }
}
