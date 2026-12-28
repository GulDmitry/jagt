package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.testsfor.Layout.Located;
import java.nio.file.Path;

final class Reached {

  private final Layout layout;
  private final Selection selection;
  private final Reaches reaches;
  private final TestTasks testTasks;
  private final TestsNaming naming;

  Reached(Layout layout, Selection selection, Index index) {
    this.layout = layout;
    this.selection = selection;
    this.reaches = index.reaches();
    testTasks = index.testTasks();
    naming = index.naming();
  }

  void take(String path) {
    reaches.testsReaching(path).forEach(this::located);
    naming.beyond(path).forEach(this::located);
    testTasks.crossing(path).stream()
        .flatMap(crossing -> naming.crossing(path, crossing).stream())
        .forEach(this::located);
  }

  private void located(String file) {
    layout.locate(file).ifPresent(at -> run(file, at));
  }

  private void named(Located at, String type) {
    testTasks
        .namedTaskOf(at.set())
        .ifPresentOrElse(
            task -> selection.namedTests().add(new Selection.NamedTest(at.module(), task, type)),
            () -> selection.batch().add(at.module() + ":" + at.set()));
  }

  private void run(String file, Located at) {
    String type = Path.of(file).getFileName().toString().replaceFirst("\\.java$", "");
    if (!at.set().equals("test")) {
      testTasks
          .taskOf(at.set(), type)
          .ifPresentOrElse(selection.tasks()::add, () -> named(at, type));
    } else if (type.endsWith("Fitness")) {
      selection.tests().add(Selection.FITNESS_TEST);
    } else if (naming.isProperty(file)) {
      selection.properties().add(at.module() + ":" + type);
    } else {
      selection.tests().add(at.module() + ":" + type);
    }
  }
}
