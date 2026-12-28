package dev.jagt.gradle.testsfor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;

final class PatternReach {

  private static final String PROBE = "\u0001probe/\u0001file";

  private static final Logger log = Logging.getLogger(PatternReach.class);

  private final Map<Pattern, List<String>> suites = new HashMap<>();

  void add(String regex, String suite) {
    try {
      Pattern pattern = Pattern.compile(regex);
      if (!pattern.matcher(PROBE).matches()) {
        suites.computeIfAbsent(pattern, _ -> new ArrayList<>()).add(suite);
      }
    } catch (PatternSyntaxException e) {
      log.debug("tests-for: a literal is no regex", e);
    }
  }

  Set<String> matching(String path) {
    String name = Path.of(path).getFileName().toString();
    Set<String> found = new LinkedHashSet<>();
    suites.forEach(
        (pattern, owners) -> {
          if (pattern.matcher(path).matches() || pattern.matcher(name).matches()) {
            found.addAll(owners);
          }
        });
    return found;
  }
}
