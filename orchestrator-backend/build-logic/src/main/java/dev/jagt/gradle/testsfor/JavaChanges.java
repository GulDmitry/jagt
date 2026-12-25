package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.testsfor.Layout.Located;
import java.nio.file.Path;
import java.util.Set;

final class JavaChanges {

  private static final String MAIN = "main";
  private static final String TOMCAT = "[A-Za-z0-9]*OnTomcat";

  private final Repo repo;
  private final Layout layout;
  private final Selection selection;
  private final TestsNaming naming;
  private final IncludedBuilds builds;

  JavaChanges(Repo repo, Layout layout, Selection selection, TestsNaming naming) {
    this.naming = naming;
    builds = new IncludedBuilds(repo, layout);
    this.repo = repo;
    this.layout = layout;
    this.selection = selection;
  }

  void take(String path) {
    layout.locate(path).ifPresentOrElse(at -> located(path, at), () -> includedBuildMain(path));
  }

  private void includedBuildMain(String path) {
    boolean library =
        path.contains("/src/main/") && builds.names().stream().anyMatch(n -> builds.holds(n, path));
    if (library) {
      testsNaming(Layout.ROOT, Path.of(path).getFileName().toString().replaceFirst("\\.java$", ""));
    }
  }

  void takeResource(String path) {
    layout.locate(path).ifPresentOrElse(at -> takeNonJava(path, at), () -> moduleRootFile(path));
  }

  private void moduleRootFile(String path) {
    layout.modules().names().stream()
        .filter(module -> Path.of(layout.unitDirectory(module)).equals(Path.of(path).getParent()))
        .forEach(
            module -> {
              selection.projects().add(module);
              selection.mainModules().add(module);
            });
  }

  private void takeNonJava(String path, Located at) {
    boolean inModule = layout.modules().names().contains(at.module());
    if (inModule && (at.set().equals(MAIN) || at.set().equals("test"))) {
      selection.mainModules().add(at.module());
    } else if (!at.set().equals(MAIN) && !at.set().equals("test") && repo.exists(path)) {
      selection.otherSets().add(at.module() + ":" + at.set());
    }
  }

  private void located(String path, Located at) {
    boolean main = at.set().equals(MAIN);
    selection.projects().add(at.module());
    if (main && layout.modules().names().contains(at.module())) {
      selection.mainModules().add(at.module());
    }
    if (main) {
      testsNaming(at.module(), TOMCAT);
    } else if (!at.set().equals("test") && repo.exists(layout.setDirectory(at))) {
      selection.otherSets().add(at.module() + ":" + at.set());
    }
    if (!repo.exists(path)) {
      if (main) {
        selection.removedMain();
      }
      return;
    }
    String type = Path.of(path).getFileName().toString().replaceFirst("\\.java$", "");
    if (at.set().equals("test") && (type.endsWith("Test") || naming.isProperty(path))) {
      testsOf(path).add(at.module() + ":" + type);
    }
    testsNaming(at.module(), type);
  }

  private void testsNaming(String module, String typeRegex) {
    naming.of(module, typeRegex).forEach(file -> testsOf(file).add(entry(file)));
  }

  private Set<String> testsOf(String file) {
    return naming.isProperty(file) ? selection.properties() : selection.tests();
  }

  private String entry(String file) {
    String module = layout.locate(file).map(Located::module).orElse("");
    return module + ":" + Path.of(file).getFileName().toString().replaceFirst("\\.java$", "");
  }
}
