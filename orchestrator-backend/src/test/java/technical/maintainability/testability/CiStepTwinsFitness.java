package technical.maintainability.testability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.Yaml;

public final class CiStepTwinsFitness implements Fitness {

  private static final List<String> WORKFLOWS = List.of("ci.yml", "codeql.yml", "base-image.yml");
  private static final List<String> TWIN_SCRIPTS =
      List.of("ci-local.sh", "linux-suite.sh", "codeql-local.sh");
  private static final String MAIN_ONLY = "refs/heads/main";
  private static final Pattern SUITE = Pattern.compile("linux-suite\\.sh\\s+([\\w-]+)");
  private static final Pattern GRADLE = Pattern.compile("gradlew\\s+(?:-\\S+\\s+)*([A-Za-z]\\w*)");
  private static final Pattern SCRIPT = Pattern.compile("([\\w-]+\\.sh)\\b");
  private static final Pattern DEFAULT_JOBS = Pattern.compile("jobs=\\$\\{\\*:-([^}]*)}");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path repository = Objects.requireNonNull(project.root().getParent());
    String ciLocal = read(repository.resolve("orchestrator-backend/scripts/ci-local.sh"));
    String twins = twinText(repository);
    List<String> without = new ArrayList<>();
    for (String workflow : WORKFLOWS) {
      Map<String, Object> parsed = load(repository.resolve(".github/workflows/" + workflow));
      untwinned(parsed, ciLocal, twins).forEach(step -> without.add(workflow + " " + step));
    }
    return Measurement.of(without);
  }

  static List<String> untwinned(Map<String, Object> workflow, String ciLocal, String twins) {
    List<String> without = new ArrayList<>();
    for (var job : mapOf(workflow.get("jobs")).entrySet()) {
      Map<String, Object> body = mapOf(job.getValue());
      if (String.valueOf(body.get("if")).contains(MAIN_ONLY)) {
        continue;
      }
      for (Object step : listOf(body.get("steps"))) {
        String run = String.valueOf(mapOf(step).get("run"));
        missingTwin(run, ciLocal, twins).ifPresent(name -> without.add(job.getKey() + " " + name));
      }
    }
    return without;
  }

  private static Optional<String> missingTwin(String run, String ciLocal, String twins) {
    var suite = SUITE.matcher(run);
    if (suite.find()) {
      return Optional.of(suite.group(1)).filter(job -> !defaultJobs(ciLocal).contains(job));
    }
    var gradle = GRADLE.matcher(run);
    if (gradle.find()) {
      return Optional.of(gradle.group(1)).filter(task -> !twins.contains(task));
    }
    var script = SCRIPT.matcher(run);
    if (script.find()) {
      return Optional.of(script.group(1)).filter(name -> !twins.contains(name));
    }
    return Optional.empty();
  }

  private static List<String> defaultJobs(String ciLocal) {
    var jobs = DEFAULT_JOBS.matcher(ciLocal);
    return jobs.find() ? List.of(jobs.group(1).trim().split("\\s+")) : List.of();
  }

  private static String twinText(Path repository) {
    StringBuilder text = new StringBuilder();
    for (String script : TWIN_SCRIPTS) {
      text.append(read(repository.resolve("orchestrator-backend/scripts/" + script)));
    }
    return text.toString();
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private static Map<String, Object> load(Path file) {
    return new Yaml().load(read(file));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> mapOf(@Nullable Object value) {
    return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
  }

  private static List<?> listOf(@Nullable Object value) {
    return value instanceof List<?> list ? list : List.of();
  }
}
