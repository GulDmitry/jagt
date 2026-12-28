package dev.jagt.gradle.audit;

import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** A base the diff cannot be read against scans, as no base does. */
public final class DependencySet {

  private static final Pattern FILES =
      Pattern.compile(
          "(^|/)((buildscript|settings)-)?gradle\\.lockfile$"
              + "|(^|/)gradle/libs\\.versions\\.toml$"
              + "|(^|/)gradle/verification-metadata\\.xml$"
              + "|(^|/)package-lock\\.json$");

  private DependencySet() {}

  public static boolean scanNeeded(
      @Nullable String base, Function<String, List<String>> changedSince) {
    return ChangedScope.touches(FILES, base, changedSince);
  }
}
