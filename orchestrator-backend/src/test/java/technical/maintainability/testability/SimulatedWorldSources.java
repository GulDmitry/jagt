package technical.maintainability.testability;

import dev.jagt.orchestrator.SourceRoots;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class SimulatedWorldSources {

  private static final String WORLD = "/job/fault/";
  private static final Pattern IMPORT = Pattern.compile("(?m)^import ([\\w.]+);");

  private SimulatedWorldSources() {}

  static Set<String> imported() {
    return SourceRoots.javaFiles()
        .filter(file -> file.toString().contains(WORLD))
        .map(SourceRoots::read)
        .flatMap(text -> IMPORT.matcher(text).results())
        .map(match -> match.group(1))
        .collect(Collectors.toSet());
  }
}
