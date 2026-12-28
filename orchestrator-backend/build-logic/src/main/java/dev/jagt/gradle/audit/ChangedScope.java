package dev.jagt.gradle.audit;

import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.gradle.api.GradleException;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;
import org.jspecify.annotations.Nullable;

final class ChangedScope {

  private static final Logger log = Logging.getLogger(ChangedScope.class);

  private ChangedScope() {}

  static boolean touches(
      Pattern inputs, @Nullable String base, Function<String, List<String>> changedSince) {
    if (base == null || base.isBlank() || base.equals("all")) {
      return true;
    }
    try {
      return changedSince.apply(base).stream().anyMatch(path -> inputs.matcher(path).find());
    } catch (GradleException e) {
      log.warn("diff against base unreadable, scan runs", e);
      return true;
    }
  }
}
