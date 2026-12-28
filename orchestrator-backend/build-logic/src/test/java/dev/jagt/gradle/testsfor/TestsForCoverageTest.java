package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TestsForCoverageTest {

  @Test
  @Tag("scenario:test-selection/a-path-reaches-no-suite")
  void everyTrackedPathReachesSomeSuiteOrIsListedWithItsReason() {
    assertThat(RealRepoModel.unreachedPaths()).isEmpty();
  }

  @Test
  @Tag("scenario:test-selection/a-test-imports-a-changed-main-class")
  void everyTestImportingTheChangedMainClassRuns() {
    assertThat(RealRepoModel.testsLeftOutWhenTheClassTheyImportChanges()).isEmpty();
  }

  @Test
  @Tag("scenario:test-selection/a-test-source-or-a-shared-test-class-changes")
  void everyTestRunsWhenItOrSharedTestClassItUsesChanges() {
    assertThat(RealRepoModel.testsLeftOutWhenTestSourceOrSharedTestClassChanges()).isEmpty();
  }

  @Test
  @Tag("scenario:test-selection/a-test-reads-a-new-folder")
  void everyRootRuleTestRunsWhenMainClassUnderItsPathLiteralChanges() {
    assertThat(RealRepoModel.rootRuleTestsLeftOutWhenOneMainClassUnderEachPathLiteralChanges())
        .isEmpty();
  }

  @Test
  @Tag("scenario:test-selection/a-flow-names-a-changed-main-class")
  void everyEndToEndFlowRunsWhenMainClassItNamesChanges() {
    assertThat(RealRepoModel.e2eSuitesLeftOutWhenOneMainClassPerPackageTheyNameChanges())
        .isEmpty();
  }
}
