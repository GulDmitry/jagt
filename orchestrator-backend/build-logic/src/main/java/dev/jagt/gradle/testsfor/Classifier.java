package dev.jagt.gradle.testsfor;

import java.util.Set;

final class Classifier {

  private final Selection selection;
  private final ScanRows scanRows;
  private final JavaChanges java;
  private final Reached reached;
  private final Others others;

  Classifier(Repo repo, Layout layout, Selection selection, Index index) {
    this.selection = selection;
    scanRows = index.scanRows();
    java = new JavaChanges(repo, layout, selection, index.naming());
    reached = new Reached(repo, layout, selection, index);
    others = new Others(repo, layout, selection, index.marks());
  }

  void take(String path) {
    if (path.endsWith(".java")) {
      java.take(path);
    } else {
      java.takeResource(path);
    }
    reached.take(path);
    Set<String> blocks = scanRows.blocksCovering(path);
    if (!blocks.isEmpty()) {
      selection.fitnessBlocks().addAll(blocks);
      selection.tests().add(Selection.FITNESS_TEST);
    }
    others.take(path);
  }

  boolean isWholeSuite(String path) {
    return others.isWholeSuite(path);
  }

  boolean isNamedInBuildFiles(String path) {
    return others.isNamedInBuildFiles(path);
  }
}
