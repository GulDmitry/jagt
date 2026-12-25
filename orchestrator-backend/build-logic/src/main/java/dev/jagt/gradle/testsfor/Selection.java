package dev.jagt.gradle.testsfor;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

final class Selection {

  enum Need {
    REMOVED_MAIN,
    BOARD,
    FITNESS,
    BUILD_LOGIC,
    DOCS_EVAL
  }

  private final Set<String> projects = new LinkedHashSet<>();
  private final Set<String> mainModules = new LinkedHashSet<>();
  private final Set<String> otherSets = new LinkedHashSet<>();
  private final Set<String> tests = new LinkedHashSet<>();
  private final Set<String> properties = new LinkedHashSet<>();
  private final Set<String> rules = new LinkedHashSet<>();
  private final Set<String> fitnessBlocks = new LinkedHashSet<>();
  private final Set<String> roleEvals = new LinkedHashSet<>();
  private final Set<String> shellTests = new LinkedHashSet<>();
  private final Set<Need> needs = EnumSet.noneOf(Need.class);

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

  Set<String> rules() {
    return rules;
  }

  void rules(String... names) {
    rules.addAll(Arrays.asList(names));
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

  void need(Need need) {
    needs.add(need);
  }

  boolean needs(Need need) {
    return needs.contains(need);
  }
}
