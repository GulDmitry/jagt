package technical.maintainability.modularity;

import dev.jagt.orchestrator.SourceRoots;
import dev.jagt.orchestrator.flow.HostMove;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.TaskMove;
import dev.jagt.orchestrator.flow.deploy.ConflictEnding;
import dev.jagt.orchestrator.flow.session.StopKind;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TableOwnersFitness implements Fitness {

  private static final List<String> MODULES = List.of("core", "usecase", "adapter", "surface");

  private static final Pattern CASE_LABELS =
      Pattern.compile("case ([A-Z_]+(?:, [A-Z_]+)*)(?: ->|:)");

  private static final Pattern SWITCH_KEYWORD = Pattern.compile("\\bswitch\\b");

  private static final Map<String, Set<String>> OWNED_ENUMS =
      Map.of(
          StopKind.class.getSimpleName(), constants(StopKind.values()),
          ConflictEnding.class.getSimpleName(), constants(ConflictEnding.values()));

  private static final Set<String> OWNED_SEALED =
      Set.of(
          ProgressStep.class.getSimpleName(),
          TaskMove.class.getSimpleName(),
          HostMove.class.getSimpleName());

  private static final Set<String> STEP_OWNERS =
      Set.of("StepPolicy", "Budgets", "Reconciler", "Stored");

  private static final Map<String, Set<String>> OWNERS =
      Map.of(
          ProgressStep.class.getSimpleName(), STEP_OWNERS,
          TaskMove.class.getSimpleName(), Set.of("TaskChart", "MoveClasses", "Resolving"),
          HostMove.class.getSimpleName(), Set.of("TaskChart", "MoveClasses", "Resolving"),
          StopKind.class.getSimpleName(), Set.of("ConflictEnding", "MasterStopKinds"),
          ConflictEnding.class.getSimpleName(), Set.of("ConflictEnding"));

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(
        MODULES.stream()
            .map(module -> project.root().resolve(module).resolve("src/main/java"))
            .filter(Files::isDirectory)
            .flatMap(SourceRoots::javaFilesUnder)
            .sorted()
            .flatMap(file -> uses(file, project.root()))
            .toList());
  }

  private static Stream<String> uses(Path file, Path root) {
    String source = SourceRoots.read(file);
    String type = typeOf(file);
    Stream<String> sealed = OWNED_SEALED.stream().filter(owned -> switchesOnSealed(source, owned));
    Stream<String> enums =
        OWNED_ENUMS.entrySet().stream()
            .filter(owned -> namesType(source, owned.getKey()))
            .filter(owned -> switchesOnEnum(source, owned.getValue()))
            .map(Map.Entry::getKey);
    Stream<String> maps =
        Stream.concat(OWNED_SEALED.stream(), OWNED_ENUMS.keySet().stream())
            .filter(owned -> mapsFrom(source, owned));
    return Stream.of(sealed, enums, maps)
        .flatMap(owned -> owned)
        .filter(
            owned -> !owned.equals(type) && !OWNERS.getOrDefault(owned, Set.of()).contains(type))
        .distinct()
        .sorted()
        .map(owned -> root.relativize(file) + " decides on " + owned);
  }

  private static boolean switchesOnSealed(String source, String owned) {
    return source.contains("case " + owned + ".") || source.contains("case null, " + owned + ".");
  }

  private static boolean namesType(String source, String owned) {
    return Pattern.compile("\\b" + owned + "\\b").matcher(source).find();
  }

  private static boolean switchesOnEnum(String source, Set<String> constants) {
    return Arrays.stream(SWITCH_KEYWORD.split(source))
        .map(segment ->
            CASE_LABELS
                .matcher(segment)
                .results()
                .flatMap(label -> Arrays.stream(label.group(1).split(", ")))
                .collect(Collectors.toSet()))
        .anyMatch(labels -> !labels.isEmpty() && constants.containsAll(labels));
  }

  private static boolean mapsFrom(String source, String owned) {
    return source.contains("EnumMap<" + owned + ",") || source.contains("Map<" + owned + ",");
  }

  private static Set<String> constants(Enum<?>... values) {
    return Arrays.stream(values).map(Enum::name).collect(Collectors.toSet());
  }

  private static String typeOf(Path file) {
    String name = file.getFileName().toString();
    return name.substring(0, name.length() - ".java".length());
  }
}
