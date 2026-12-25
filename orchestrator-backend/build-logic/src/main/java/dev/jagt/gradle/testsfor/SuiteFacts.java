package dev.jagt.gradle.testsfor;

import java.util.LinkedHashSet;
import java.util.Set;

record SuiteFacts(
    Set<String> roots,
    Set<String> suffixes,
    Set<String> names,
    Set<String> references,
    Set<String> patterns,
    boolean lists) {

  SuiteFacts merge(SuiteFacts other) {
    return new SuiteFacts(
        union(roots, other.roots),
        union(suffixes, other.suffixes),
        union(names, other.names),
        Set.of(),
        union(patterns, other.patterns),
        lists || other.lists);
  }

  SuiteFacts withName(String name) {
    return new SuiteFacts(roots, suffixes, union(names, Set.of(name)), references, patterns, lists);
  }

  private static Set<String> union(Set<String> first, Set<String> second) {
    Set<String> merged = new LinkedHashSet<>(first);
    merged.addAll(second);
    return merged;
  }
}
