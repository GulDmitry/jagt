package fitness.scan;

import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Project;
import fitness.core.Reason;
import fitness.core.run.SourceRoots;
import fitness.scan.select.Candidates;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.jspecify.annotations.Nullable;

final class ScanValidation {

  private static final String PER = "per";
  private static final String LINE = "line";
  private static final String MATCH = "match";

  private ScanValidation() {}

  static void validate(FitnessFunction function, Project project) {
    Map<String, Object> selectors = function.selectors();
    String key = function.section() + "." + function.id();
    if (!Candidates.TRACKED.equals(selectors.get("set"))) {
      SourceRoots.validate(function, project);
    }
    if (selectors.get("set") == null && selectors.get("glob") == null) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + ".glob");
    }
    if (selectors.get("regex") instanceof String text) {
      compiles(key, text, MATCH.equals(selectors.get(PER)));
    }
    if (!(selectors.get("requires") instanceof String)) {
      validateMeasure(function, key);
    }
  }

  private static void compiles(String key, String text, boolean needsGroup) {
    Pattern pattern;
    try {
      pattern = Pattern.compile(text);
    } catch (PatternSyntaxException e) {
      throw new FitnessConfigException(Reason.UNKNOWN_SELECTOR, key + ".regex", e);
    }
    if (needsGroup && pattern.matcher("").groupCount() == 0) {
      throw new FitnessConfigException(Reason.UNKNOWN_SELECTOR, key + ".regex");
    }
  }

  private static void validateMeasure(FitnessFunction function, String key) {
    Map<String, Object> selectors = function.selectors();
    Object per = selectors.get(PER);
    boolean hasRegex = selectors.get("regex") instanceof String;
    if (!(selectors.get("measure") instanceof String measure)) {
      requireRegexFor(per, hasRegex, key);
      return;
    }
    if (!Measures.hasListing(per, measure)) {
      validateSizing(per, measure, hasRegex, key);
    }
  }

  private static void requireRegexFor(@Nullable Object per, boolean hasRegex, String key) {
    if (!hasRegex && (LINE.equals(per) || MATCH.equals(per))) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + ".regex");
    }
  }

  private static void validateSizing(
      @Nullable Object per, String measure, boolean hasRegex, String key) {
    if (per == null) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + ".per");
    }
    if (!Measures.hasSizing(per, measure)) {
      throw new FitnessConfigException(Reason.UNKNOWN_SELECTOR, key + ".measure");
    }
    if ("section".equals(per) && !hasRegex) {
      throw new FitnessConfigException(Reason.MISSING_KEY, key + ".regex");
    }
  }
}
