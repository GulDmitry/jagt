package dev.jagt.gradle.propertytests;

import java.util.List;
import org.gradle.api.internal.tasks.testing.filter.DefaultTestFilter;
import org.gradle.api.tasks.testing.Test;

/** What the property task follows: only a `test` run no `--tests` filter narrowed. */
public final class PropertyTests {

  private PropertyTests() {}

  public static List<String> finalizersOf(Test test, String propertyTask) {
    // Only the internal class holds the patterns `--tests` sets.
    DefaultTestFilter filter = (DefaultTestFilter) test.getFilter();
    boolean filtered =
        !filter.getCommandLineIncludePatterns().isEmpty() || !filter.getIncludePatterns().isEmpty();
    return filtered ? List.of() : List.of(propertyTask);
  }
}
