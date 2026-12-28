package technical.maintainability.modularity;

import dev.jagt.orchestrator.SourceRoots;
import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
import dev.jagt.orchestrator.task.stop.StopReason;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class StopWritersFitness implements Fitness {

  private static final List<String> MODULES = List.of("core", "usecase", "adapter", "surface");

  private static final Pattern BUILDS =
      Pattern.compile(
          "(?:new StopDue\\(|\\bstop\\(|\\bowe\\(|\\bstopped\\()\\s*"
              + "(?:[\\w.]+(?:\\(\\))?\\s*,\\s*)?(?:TaskStop\\.)?Trigger\\.([A-Z_]+)");

  private static final Pattern ROW_DUE = Pattern.compile("\\bStopRow\\.([A-Z_]+)\\.due\\(");

  private static final Pattern NEW_STOP = Pattern.compile("\\bnew TaskStop\\(");

  private static final Pattern ENDS = Pattern.compile("\\bEnds\\.([A-Z_]+)");

  private static final String STOP_DEFINITION = "TaskStop";

  private static final String STOP_GATE = "StepPolicy";

  private static final Map<Trigger, Set<String>> EXPECTED_WRITERS =
      Map.ofEntries(
          Map.entry(Trigger.STALLED, Set.of("LoopBreaker")),
          Map.entry(Trigger.SHIPS, Set.of("LoopBreaker")),
          Map.entry(Trigger.ROUNDS, Set.of("LoopBreaker")),
          Map.entry(Trigger.PACE, Set.of("LoopBreaker")),
          Map.entry(Trigger.MISS, Set.of("CaseDoor", "RefusedReplies")),
          Map.entry(Trigger.CHECKS, Set.of("StepPolicy")),
          Map.entry(Trigger.SILENT, Set.of("StepPolicy")),
          Map.entry(Trigger.DEPLOY_UNREAD, Set.of("StepPolicy")),
          Map.entry(Trigger.INFRA, Set.of("StepPolicy", "InfraRerunEffect")),
          Map.entry(Trigger.UNCHANGED_FAILURE, Set.of("RepeatedFailure")),
          Map.entry(Trigger.BASE_RED, Set.of("RepeatedFailure")),
          Map.entry(Trigger.WAIT, Set.of("ReportEffects")),
          Map.entry(Trigger.NOT_REPRODUCIBLE, Set.of("ReportEffects")),
          Map.entry(Trigger.ACCEPTANCE_FAILED, Set.of("CheckerOutcomes")),
          Map.entry(Trigger.ACCEPTANCE_UNREAD, Set.of("CheckerOutcomes")),
          Map.entry(Trigger.USAGE_LIMIT, Set.of("RateLimitEnding")),
          Map.entry(Trigger.FRESH_STARTS, Set.of("FreshStartBudget")),
          Map.entry(Trigger.PROTECTED_PATH, Set.of("ProtectedHandBack")),
          Map.entry(Trigger.BUDGET, Set.of("BudgetEffect", "CheckerOutcomes")),
          Map.entry(Trigger.PAUSE, Set.of("PauseCapability", "TaskStops")),
          Map.entry(
              Trigger.UNOWNED,
              Set.of(
                  "MasterAsker",
                  "MasterVerdicts",
                  "ConflictStall",
                  "RevertCapability",
                  "MasterStopJob",
                  "BrakeStops")));

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Map<String, String> sources = mainSources(project.root());
    Map<Trigger, Set<String>> built = builtBy(sources);
    Set<String> read = endsRead(sources);
    return Measurement.of(
        Stream.of(
                Arrays.stream(Trigger.values()).flatMap(trigger -> writers(trigger, built)),
                Arrays.stream(Trigger.Ends.values()).flatMap(ends -> endings(ends, read)),
                Arrays.stream(StopReason.values()).flatMap(StopWritersFitness::reasons),
                constructors(sources),
                bypassingRows(sources))
            .flatMap(violations -> violations)
            .toList());
  }

  private static Stream<String> constructors(Map<String, String> sources) {
    return sources.entrySet().stream()
        .filter(source -> !STOP_DEFINITION.equals(source.getKey()))
        .filter(source -> !STOP_GATE.equals(source.getKey()))
        .filter(source -> NEW_STOP.matcher(source.getValue()).find())
        .map(source -> source.getKey() + " builds a TaskStop outside " + STOP_GATE);
  }

  private static Stream<String> bypassingRows(Map<String, String> sources) {
    Set<String> rows =
        Arrays.stream(StopRow.values()).map(StopRow::name).collect(Collectors.toSet());
    return sources.entrySet().stream()
        .filter(source -> !STOP_GATE.equals(source.getKey()))
        .flatMap(source ->
            BUILDS
                .matcher(source.getValue())
                .results()
                .map(found -> found.group(1))
                .filter(rows::contains)
                .distinct()
                .map(trigger -> trigger + ": " + source.getKey() + " builds it without its StopRow")
                .sorted());
  }

  private static Stream<String> writers(Trigger trigger, Map<Trigger, Set<String>> built) {
    Set<String> expected = EXPECTED_WRITERS.getOrDefault(trigger, Set.of());
    Set<String> found = built.getOrDefault(trigger, Set.of());
    Stream<String> missing =
        expected.stream()
            .filter(writer -> !found.contains(writer))
            .map(writer -> trigger + ": its row names " + writer + ", which does not build it");
    Stream<String> unlisted =
        found.stream()
            .filter(writer -> !expected.contains(writer))
            .map(writer -> trigger + ": " + writer + " builds it outside the trigger's row");
    return Stream.concat(missing, unlisted);
  }

  private static Stream<String> endings(Trigger.Ends ends, Set<String> read) {
    boolean used = Arrays.stream(Trigger.values()).anyMatch(trigger -> trigger.endsOn(ends));
    Stream<String> noTrigger = used ? Stream.empty() : Stream.of(ends + ": no trigger ends on it");
    Stream<String> noReader =
        read.contains(ends.name()) ? Stream.empty() : Stream.of(ends + ": no class reads it");
    return Stream.concat(noTrigger, noReader);
  }

  private static Stream<String> reasons(StopReason reason) {
    boolean raised =
        Arrays.stream(Trigger.values())
            .anyMatch(trigger -> StopReason.of(trigger).filter(reason::equals).isPresent());
    return raised ? Stream.empty() : Stream.of(reason + ": no trigger carries it");
  }

  private static Map<Trigger, Set<String>> builtBy(Map<String, String> sources) {
    return sources.entrySet().stream()
        .flatMap(source ->
            Stream.of(BUILDS, ROW_DUE)
                .flatMap(pattern -> pattern.matcher(source.getValue()).results())
                .map(found -> Map.entry(Trigger.valueOf(found.group(1)), source.getKey())))
        .collect(
            Collectors.groupingBy(
                Map.Entry::getKey,
                () -> new EnumMap<>(Trigger.class),
                Collectors.mapping(Map.Entry::getValue, Collectors.toSet())));
  }

  private static Set<String> endsRead(Map<String, String> sources) {
    return sources.entrySet().stream()
        .filter(source -> !STOP_DEFINITION.equals(source.getKey()))
        .flatMap(source -> ENDS.matcher(source.getValue()).results())
        .map(found -> found.group(1))
        .collect(Collectors.toSet());
  }

  private static Map<String, String> mainSources(Path root) {
    Map<String, String> sources = new TreeMap<>();
    MODULES.stream()
        .map(module -> root.resolve(module).resolve("src/main/java"))
        .filter(Files::isDirectory)
        .flatMap(SourceRoots::javaFilesUnder)
        .forEach(file -> {
          String name = file.getFileName().toString();
          sources.put(
              name.substring(0, name.length() - ".java".length()),
              SourceRoots.read(file).replaceAll("\\s+", " "));
        });
    return sources;
  }
}
