package dev.jagt.gradle.testsfor;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Scenarios {

  private static final Pattern TITLE = Pattern.compile("(?m)^#### Scenario: (.+?)\\s*$");
  private static final Pattern DELTA =
      Pattern.compile("^openspec/changes/(?:.+/)?specs/([^/]+)/spec\\.md$");
  private static final Pattern OTHER = Pattern.compile("[^a-z0-9]+");
  private static final Pattern EDGE_DASH = Pattern.compile("^-|-$");

  private Scenarios() {}

  static String slug(String title) {
    String dashed = OTHER.matcher(title.toLowerCase(Locale.ROOT)).replaceAll("-");
    return EDGE_DASH.matcher(dashed).replaceAll("");
  }

  static List<String> idsIn(String capability, String specText) {
    return TITLE.matcher(specText).results()
        .map(found -> capability + "/" + slug(found.group(1)))
        .toList();
  }

  static Optional<String> capabilityOfDelta(String path) {
    Matcher delta = DELTA.matcher(path);
    return delta.matches() ? Optional.of(delta.group(1)) : Optional.empty();
  }
}
