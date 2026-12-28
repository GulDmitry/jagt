package dev.jagt.gradle.testsfor;

record Index(
    Reaches reaches,
    TestTasks testTasks,
    ScanRows scanRows,
    ScenarioMarks marks,
    TestsNaming naming) {

  static Index of(Repo repo, Layout layout) {
    SourceSets sourceSets = new SourceSets(repo, layout);
    return new Index(
        new Reaches(repo, layout, sourceSets),
        new TestTasks(repo, layout),
        ScanRows.of(repo.linesOf("fitness.yml"), layout.backend()),
        new ScenarioMarks(repo, layout),
        new TestsNaming(repo, layout, sourceSets));
  }
}
