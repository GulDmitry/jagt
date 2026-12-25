package dev.jagt.gradle.testsfor;

final class Others {

  private final Selection selection;
  private final ScenarioTests scenarioTests;
  private final RoleEvals roleEvals;
  private final BuildChanges builds;

  Others(Repo repo, Layout layout, Selection selection, ScenarioMarks marks) {
    this.selection = selection;
    builds = new BuildChanges(repo, layout, selection);
    scenarioTests = new ScenarioTests(repo, layout, selection, builds, marks);
    roleEvals = new RoleEvals(repo, selection);
  }

  void take(String path) {
    scenarioTests.take(path);
    roleEvals.take(path);
    if (path.endsWith(".bats")) {
      selection.shellTests().add(path);
    }
    builds.take(path);
  }

  boolean isWholeSuite(String path) {
    return builds.isWholeSuite(path);
  }

  boolean isNamedInBuildFiles(String path) {
    return builds.isNamedInBuildFiles(path);
  }
}
