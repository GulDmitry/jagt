package dev.jagt.orchestrator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class FixtureRoots {

  private static final Path BACKEND = Path.of(".");

  private FixtureRoots() {}

  public static boolean isFixture(Path root) {
    Path module = SourceRoots.moduleOf(root);
    boolean harness =
        !module.equals(Path.of(".")) && !consumedModules().contains(module.toString());
    return SourceRoots.isTest(root) || harness;
  }

  private static Set<String> consumedModules() {
    Pattern project = Pattern.compile("project\\(':(\\w+)'\\)");
    try (Stream<Path> tree = Files.walk(BACKEND, 2)) {
      return tree.filter(path -> "build.gradle".equals(path.getFileName().toString()))
          .flatMap(path -> project.matcher(SourceRoots.read(path)).results())
          .map(match -> match.group(1))
          .collect(Collectors.toSet());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk " + BACKEND, e);
    }
  }
}
