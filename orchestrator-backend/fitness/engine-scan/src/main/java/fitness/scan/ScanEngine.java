package fitness.scan;

import fitness.core.Direction;
import fitness.core.Engine;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import fitness.scan.select.Candidates;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public final class ScanEngine implements Engine {

  @Override
  public String name() {
    return "scan";
  }

  @Override
  public Map<String, Set<String>> vocabulary() {
    return Map.of(
        "kind", Set.of("file", "directory"),
        "per",
            Set.of(
                "file",
                "name",
                "line",
                "match",
                "section",
                "sentence",
                "method",
                "duplicate",
                "test",
                "package",
                "link",
                "project"),
        "measure",
            Set.of(
                "lines",
                "characters",
                "words",
                "tokens",
                "cognitive-complexity",
                "mocked-types",
                "classes",
                "comment-percent",
                "assertionless",
                "unresolved",
                "nested"),
        "set", Set.of(),
        "glob", Set.of(),
        "requires", Set.of(),
        "regex", Set.of(),
        "machine", Set.of("paths"),
        "except", Set.of());
  }

  @Override
  public Set<String> needs(FitnessFunction function) {
    String measure = String.valueOf(function.selectors().get("measure"));
    boolean pmd = Set.of("cognitive-complexity", "tokens").contains(measure);
    return pmd ? Set.of("pmd") : Set.of();
  }

  @Override
  public Map<String, String> libraries() {
    return Map.of("pmd", "net.sourceforge.pmd.PMDConfiguration");
  }

  @Override
  public void validate(FitnessFunction function, Project project) {
    ScanValidation.validate(function, project);
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    List<Path> files = Candidates.of(function, project);
    if (files.isEmpty() && checksFiles(function)) {
      return new Measurement(
          function.threshold().limit() + 1, List.of("matches no file: " + scope(function)));
    }
    if (function.selectors().get("requires") instanceof String required) {
      return Measurement.of(lacking(project, files, required, Sources.regex(function)));
    }
    if (function.selectors().get("measure") instanceof String measure) {
      return Measures.measure(function, project, files, measure);
    }
    return Measurement.of(FileItems.of(function, project, files, Sources.regex(function)));
  }

  private static boolean checksFiles(FitnessFunction function) {
    Map<String, Object> selectors = function.selectors();
    boolean listsTheFiles =
        !selectors.containsKey("measure")
            && !selectors.containsKey("requires")
            && !selectors.containsKey("regex")
            && Set.of("file", "name")
                .contains(String.valueOf(selectors.getOrDefault("per", "file")));
    return function.threshold().direction() == Direction.MAX && !listsTheFiles;
  }

  private static String scope(FitnessFunction function) {
    Object glob = function.selectors().get("glob");
    return String.valueOf(glob != null ? glob : function.selectors().get("set"));
  }

  private static List<String> lacking(
      Project project, List<Path> files, String required, @Nullable Pattern holds) {
    return files.stream()
        .map(Path::getParent)
        .distinct()
        .filter(directory -> {
          Path file = directory.resolve(required);
          return !Files.isRegularFile(file)
              || (holds != null && !holds.matcher(Sources.read(file)).find());
        })
        .map(directory -> Sources.relative(project, directory))
        .toList();
  }
}
