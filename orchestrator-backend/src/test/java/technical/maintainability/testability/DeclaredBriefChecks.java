package technical.maintainability.testability;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

record DeclaredBriefChecks(List<Check> checks) {

  static DeclaredBriefChecks parse(String yaml) {
    Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
    if (!(root instanceof List<?> rows)) {
      return new DeclaredBriefChecks(List.of());
    }
    return new DeclaredBriefChecks(
        rows.stream()
            .map(row -> (Map<?, ?>) row)
            .map(row ->
                new Check(
                    String.valueOf(row.get("role")),
                    String.valueOf(row.get("covers")).strip().replaceAll("\\s+", " "),
                    String.valueOf(row.get("test"))))
            .toList());
  }

  static DeclaredBriefChecks read(Path file) {
    if (!Files.exists(file)) {
      return new DeclaredBriefChecks(List.of());
    }
    try {
      return parse(Files.readString(file));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  List<String> fragmentsOf(String role) {
    return checks.stream().filter(check -> check.role().equals(role)).map(Check::covers).toList();
  }

  List<String> unbacked(Path sources) {
    List<Path> files = testFiles(sources);
    return checks.stream()
        .filter(check -> files.stream().noneMatch(file -> declares(file, check)))
        .map(check -> check.role() + "/checks: names no test method: " + check.test())
        .toList();
  }

  private static boolean declares(Path file, Check check) {
    if (!file.getFileName().toString().equals(check.className() + ".java")) {
      return false;
    }
    try {
      return Files.readString(file).contains("void " + check.method() + "(");
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private static List<Path> testFiles(Path sources) {
    try (Stream<Path> walk = Files.walk(sources)) {
      return walk.filter(file -> file.toString().endsWith("Test.java"))
          .filter(file -> file.toString().contains("/src/test/"))
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + sources, e);
    }
  }

  record Check(String role, String covers, String test) {

    String className() {
      return test.substring(0, test.indexOf('#'));
    }

    String method() {
      return test.substring(test.indexOf('#') + 1);
    }
  }
}
