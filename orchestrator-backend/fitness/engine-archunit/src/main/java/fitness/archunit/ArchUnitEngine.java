package fitness.archunit;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import fitness.core.Engine;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import fitness.core.Reason;
import fitness.core.run.SourceRoots;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class ArchUnitEngine implements Engine {

  private static final String KIND = "kind";
  private static final String ANNOTATED = "annotated";
  private static final String MODULE_ISOLATION = "module-isolation";

  private final ClassDirectories directories = new ClassDirectories();

  @Override
  public String name() {
    return "archunit";
  }

  @Override
  public Map<String, Set<String>> vocabulary() {
    return Map.ofEntries(
        Map.entry(KIND, Set.of("class", "field", "method")),
        Map.entry("set", Set.of()),
        Map.entry("interface", Set.of("true", "false")),
        Map.entry("static", Set.of("true", "false")),
        Map.entry("mutable", Set.of("true", "false")),
        Map.entry("assignableTo", Set.of()),
        Map.entry(ANNOTATED, Set.of()),
        Map.entry("calls", Set.of()),
        Map.entry("without", Set.of()),
        Map.entry("except", Set.of()),
        Map.entry(
            "measure",
            Set.of(
                "constructor-parameters",
                MODULE_ISOLATION,
                "single-implementer",
                "flag-arguments",
                "static-helpers",
                "duplicate-simple-names",
                "declared-methods")),
        Map.entry("package", Set.of()));
  }

  @Override
  public Set<String> needs(FitnessFunction function) {
    return Set.of("archunit");
  }

  @Override
  public Map<String, String> libraries() {
    return Map.of("archunit", "com.tngtech.archunit.core.importer.ClassFileImporter");
  }

  @Override
  public void validate(FitnessFunction function, Project project) {
    SourceRoots.validate(function, project);
    if (function.selectors().get("except") instanceof String names) {
      JavaClasses imported =
          directories.of(project, String.valueOf(function.selectors().getOrDefault("set", "main")));
      Pattern.compile(",")
          .splitAsStream(names)
          .filter(entry ->
              !imported.isEmpty()
                  && imported.stream()
                      .noneMatch(OwnerSelection.matches(entry, project.basePackage())))
          .findFirst()
          .ifPresent(entry -> {
            throw new FitnessConfigException(
                Reason.BAD_EXCEPT, function.section() + "." + function.id() + ".except: " + entry);
          });
    }
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Map<String, Object> selectors = function.selectors();
    String set = String.valueOf(selectors.getOrDefault("set", "main"));
    JavaClasses imported = directories.of(project, set);
    if (MODULE_ISOLATION.equals(selectors.get("measure"))) {
      return ModuleIsolation.measure(imported, project);
    }
    List<JavaClass> owners =
        imported.stream().filter(OwnerSelection.owner(selectors, project.basePackage())).toList();
    if (selectors.get("calls") instanceof String call) {
      return Measurement.of(Members.calls(owners, call, selectors.get("without")));
    }
    return switch (String.valueOf(selectors.getOrDefault(KIND, "class"))) {
      case "field" -> Measurement.of(Members.fields(owners, selectors));
      case "method" -> Measurement.of(Members.methods(owners, selectors));
      case null, default -> ClassMeasures.measure(function, owners);
    };
  }
}
