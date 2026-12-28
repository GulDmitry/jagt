package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.testsfor.Layout.Located;
import java.util.List;
import java.util.Optional;

final class ScenarioTests {

  private final Repo repo;
  private final Layout layout;
  private final Selection selection;
  private final BuildChanges builds;
  private final ScenarioMarks marks;

  ScenarioTests(
      Repo repo, Layout layout, Selection selection, BuildChanges builds, ScenarioMarks marks) {
    this.builds = builds;
    this.marks = marks;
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
    ids.stream().flatMap(id -> marks.filesNaming(id).stream()).forEach(this::run);
  }

  private void run(String file) {
    if (file.endsWith(".js")) {
      builds.take(file);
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
