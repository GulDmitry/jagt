package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.testsfor.Layout.Located;
import java.nio.file.Path;

final class Reached {

  private final Repo repo;
  private final Layout layout;
  private final Selection selection;
  private final Reaches reaches;
  private final TestTasks testTasks;

  Reached(Repo repo, Layout layout, Selection selection, Index index) {
    this.repo = repo;
    this.layout = layout;
    this.selection = selection;
    this.reaches = index.reaches();
    testTasks = index.testTasks();
  }

  void take(String path) {
    reaches.testsReaching(path).forEach(file -> layout.locate(file).ifPresent(at -> run(file, at)));
  }

  private void run(String file, Located at) {
    String type = Path.of(file).getFileName().toString().replaceFirst("\\.java$", "");
    if (!at.set().equals("test")) {
      testTasks
          .taskOf(at.set(), type)
          .ifPresentOrElse(
              selection.tasks()::add, () -> selection.batch().add(at.module() + ":" + at.set()));
    } else if (type.endsWith("Fitness")) {
      selection.tests().add(Selection.FITNESS_TEST);
    } else if (repo.holds(file, text -> text.contains("import net.jqwik."))) {
      selection.properties().add(at.module() + ":" + type);
    } else {
      selection.tests().add(at.module() + ":" + type);
    }
  }
}
