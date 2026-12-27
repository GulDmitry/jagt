package dev.jagt.gradle.testsfor;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Stream;

final class Selection {

  static final String FITNESS_TEST = "root:FitnessTest";

  private final Set<String> projects = new LinkedHashSet<>();
  private final Set<String> mainModules = new LinkedHashSet<>();
  private final Set<String> otherSets = new LinkedHashSet<>();
  private final Set<String> tests = new LinkedHashSet<>();
  private final Set<String> properties = new LinkedHashSet<>();
  private final Set<String> fitnessBlocks = new LinkedHashSet<>();
  private final Set<String> roleEvals = new LinkedHashSet<>();
  private final Set<String> shellTests = new LinkedHashSet<>();
  private final Set<String> tasks = new LinkedHashSet<>();
  private final Set<String> builds = new LinkedHashSet<>();
  private final Set<String> batch = new LinkedHashSet<>();
  private final Set<String> npmDirectories = new LinkedHashSet<>();
  private final Set<NamedTest> namedTests = new LinkedHashSet<>();
  private boolean removedMain;

  Set<String> projects() {
    return projects;
  }

  Set<String> mainModules() {
    return mainModules;
  }

  Set<String> otherSets() {
    return otherSets;
  }

  Set<String> tests() {
    return tests;
  }

  Set<String> properties() {
    return properties;
  }

  Set<String> fitnessBlocks() {
    return fitnessBlocks;
  }

  Set<String> roleEvals() {
    return roleEvals;
  }

  Set<String> shellTests() {
    return shellTests;
  }

  Set<String> tasks() {
    return tasks;
  }

  Set<String> builds() {
    return builds;
  }

  Set<String> batch() {
    return batch;
  }

  Set<String> npmDirectories() {
    return npmDirectories;
  }

  Set<NamedTest> namedTests() {
    return namedTests;
  }

  void removedMain() {
    removedMain = true;
  }

  boolean hasRemovedMain() {
    return removedMain;
  }

  void merge(Selection other) {
    projects.addAll(other.projects);
    mainModules.addAll(other.mainModules);
    otherSets.addAll(other.otherSets);
    tests.addAll(other.tests);
    properties.addAll(other.properties);
    fitnessBlocks.addAll(other.fitnessBlocks);
    roleEvals.addAll(other.roleEvals);
    shellTests.addAll(other.shellTests);
    tasks.addAll(other.tasks);
    builds.addAll(other.builds);
    npmDirectories.addAll(other.npmDirectories);
    batch.addAll(other.batch);
    namedTests.addAll(other.namedTests);
    removedMain |= other.removedMain;
  }

  boolean runsAnyTest() {
    return Stream.of(
            tests,
            properties,
            mainModules,
            fitnessBlocks,
            roleEvals,
            shellTests,
            tasks,
            builds,
            npmDirectories,
            otherSets,
            batch,
            namedTests)
        .anyMatch(set -> !set.isEmpty());
  }

  record NamedTest(String module, String task, String type) {}
}
