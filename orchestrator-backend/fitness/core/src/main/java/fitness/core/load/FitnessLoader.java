package fitness.core.load;

import fitness.core.Engine;
import fitness.core.Fitness;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Project;
import fitness.core.Reason;
import fitness.core.Section;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class FitnessLoader {

  private final FitnessFunctionReader reader;
  private final boolean toolsOnly;

  public FitnessLoader(Collection<Engine> engines, Collection<Fitness> fitnesses) {
    this(engines, fitnesses, false);
  }

  private FitnessLoader(
      Collection<Engine> engines, Collection<Fitness> fitnesses, boolean toolsOnly) {
    reader =
        new FitnessFunctionReader(
            index(engines, Engine::name, Reason.DUPLICATE_ENGINE),
            index(fitnesses, Fitness::id, Reason.DUPLICATE_ID));
    this.toolsOnly = toolsOnly;
  }

  public static <T> Map<String, T> index(
      Collection<T> providers, Function<T, String> name, Reason duplicate) {
    Map<String, T> byName = new LinkedHashMap<>();
    for (T provider : providers) {
      if (byName.putIfAbsent(name.apply(provider), provider) != null) {
        throw new FitnessConfigException(duplicate, name.apply(provider));
      }
    }
    return byName;
  }

  /**
   * Reads only the functions a build tool measures, so a build holding no engine and no project
   * class can load the file.
   */
  public static FitnessLoader forTools() {
    return new FitnessLoader(List.of(), List.of(), true);
  }

  public FitnessConfig load(Path file) {
    try {
      return parse(Files.readString(file), file.toAbsolutePath().getParent());
    } catch (IOException e) {
      throw new FitnessConfigException(Reason.UNREADABLE, file.toString(), e);
    }
  }

  public FitnessConfig parse(String yaml, Path directory) {
    Map<String, Object> document = ConfigDocument.read(yaml);
    if (!Integer.valueOf(1).equals(document.get("schema"))) {
      throw new FitnessConfigException(Reason.BAD_SCHEMA, "schema");
    }
    Project project = ProjectReader.read(document, directory);
    List<FitnessFunction> functions = functions(document, directory);
    functions.forEach(function -> validate(function, project));
    return new FitnessConfig(project, functions);
  }

  private void validate(FitnessFunction function, Project project) {
    Engine engine = reader.engineNamed(function.engine());
    if (engine != null) {
      engine.validate(function, project);
    }
  }

  private List<FitnessFunction> functions(Map<String, Object> document, Path directory) {
    List<FitnessFunction> functions = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    DeclaredTree.check(document);
    for (Section section : ReservedTree.sections()) {
      Map<String, Object> declared = DeclaredTree.declared(document, section);
      declared.forEach((id, raw) -> {
        if (toolsOnly && !measuredByTool(raw)) {
          return;
        }
        if (!ids.add(id)) {
          throw new FitnessConfigException(Reason.DUPLICATE_ID, id);
        }
        functions.add(reader.read(section, id, raw, directory));
      });
    }
    return functions;
  }

  private static boolean measuredByTool(Object raw) {
    return raw instanceof Map<?, ?> map && FitnessFunction.TOOL_ENGINE.equals(map.get("engine"));
  }
}
