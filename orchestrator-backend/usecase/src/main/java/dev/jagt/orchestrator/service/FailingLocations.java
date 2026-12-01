package dev.jagt.orchestrator.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The source files a build log names as failing, as {@code path:line} locations. */
final class FailingLocations {

  private static final Pattern LOCATION = Pattern.compile("(\\S+\\.[A-Za-z]{1,6}):\\d+");

  private FailingLocations() {}

  /**
   * Each file {@code output} names, relative to the first of {@code roots} it lies under, in order.
   */
  static Set<String> in(String output, List<String> roots) {
    Set<String> files = new LinkedHashSet<>();
    Matcher location = LOCATION.matcher(output);
    while (location.find()) {
      files.add(relative(location.group(1), roots));
    }
    return files;
  }

  private static String relative(String file, List<String> roots) {
    return roots.stream()
        .map(root -> root.endsWith("/") ? root : root + "/")
        .filter(file::startsWith)
        .findFirst()
        .map(root -> file.substring(root.length()))
        .orElse(file);
  }
}
