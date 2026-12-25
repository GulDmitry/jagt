package dev.jagt.gradle.testsfor;

import java.util.List;
import java.util.regex.Pattern;

record IncludedBuilds(Repo repo, Layout layout) {

  private static final Pattern INCLUDE = Pattern.compile("(?m)^\\s*includeBuild\\s+'([\\w-]+)'");

  List<String> names() {
    return INCLUDE
        .matcher(String.join("\n", repo.linesOf(layout.inBackend("settings.gradle"))))
        .results()
        .map(found -> found.group(1))
        .distinct()
        .toList();
  }

  boolean isPluginBuild(String name) {
    return repo.linesOf(layout.inBackend(name + "/build.gradle")).stream()
        .anyMatch(line -> line.contains("gradlePlugin"));
  }

  boolean holds(String name, String path) {
    return path.startsWith(layout.inBackend(name + "/"));
  }
}
