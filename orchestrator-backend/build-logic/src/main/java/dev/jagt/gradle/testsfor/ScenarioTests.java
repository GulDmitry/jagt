package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.testsfor.Layout.Located;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

final class ScenarioTests {

  private static final List<String> MARKED = List.of(".java", ".js", ".bats", ".yml");

  private final Repo repo;
  private final Layout layout;
  private final Selection selection;

  ScenarioTests(Repo repo, Layout layout, Selection selection) {
    this.repo = repo;
    this.layout = layout;
    this.selection = selection;
  }

  void take(String path) {
    Optional<String> capability = Scenarios.capabilityOfDelta(path);
    if (capability.isEmpty() || !repo.exists(path)) {
      return;
    }
    List<String> ids = Scenarios.idsIn(capability.get(), String.join("\n", repo.linesOf(path)));
    if (ids.isEmpty()) {
      return;
    }
    Pattern marker =
        Pattern.compile(
            "scenario:\\s*\"?(?:"
                + String.join("|", ids.stream().map(Pattern::quote).toList())
                + ")(?![a-z0-9-])");
    List<String> directories = List.of(layout.backend(), "board", "scripts", "roles", "harness");
    repo.filesWhoseText(text -> marker.matcher(text).find(), directories).stream()
        .filter(file -> MARKED.stream().anyMatch(file::endsWith))
        .forEach(this::run);
  }

  private void run(String file) {
    if (file.endsWith(".js")) {
      selection.need(Selection.Need.BOARD);
    } else if (file.endsWith(".bats")) {
      selection.shellTests().add(file);
    } else if (file.endsWith(".yml")) {
      roleOf(file).ifPresent(role -> selection.roleEvals().add(role));
    } else {
      layout.locate(file).ifPresent(at -> javaTest(file, at));
    }
  }

  private static Optional<String> roleOf(String file) {
    String[] parts = file.split("/");
    return parts.length > 2 && parts[0].equals("roles") && parts[2].equals("eval")
        ? Optional.of(parts[1])
        : Optional.empty();
  }

  private void javaTest(String file, Located at) {
    if (at.set().equals("test")) {
      String type = file.substring(file.lastIndexOf('/') + 1).replaceFirst("\\.java$", "");
      selection.projects().add(at.module());
      selection.tests().add(at.module() + ":" + type);
    } else {
      selection.otherSets().add(at.module() + ":" + at.set());
    }
  }
}
