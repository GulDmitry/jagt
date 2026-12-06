package dev.jagt.orchestrator.protocol;

import static dev.jagt.orchestrator.protocol.WireValues.absent;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What stops a session from finishing alone: the repository it lacks, and the checks nobody ran.
 * {@code unverified} null says nothing about them, empty clears the list.
 */
public record Blocked(@Nullable String needsProject, @Nullable List<String> unverified) {

  public Blocked {
    needsProject = absent(needsProject);
    unverified = cleaned(unverified);
  }

  private static @Nullable List<String> cleaned(@Nullable List<String> unverified) {
    return unverified == null
        ? null
        : unverified.stream()
            .map(WireValues::absent)
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList();
  }

  public static Blocked none() {
    return new Blocked(null, null);
  }
}
