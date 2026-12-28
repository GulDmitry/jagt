package dev.jagt.gradle.testsfor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class ScenarioMarks {

  private static final List<String> MARKED = List.of(".java", ".js", ".bats", ".yml");
  private static final Pattern MARK = Pattern.compile("scenario:\\s*\"?([a-z0-9][a-z0-9/-]*)");

  private final Repo repo;
  private final Layout layout;
  private Map<String, List<String>> files;

  ScenarioMarks(Repo repo, Layout layout) {
    this.repo = repo;
    this.layout = layout;
  }

  List<String> filesNaming(String id) {
    if (files == null) {
      files = scan();
    }
    return files.getOrDefault(id, List.of());
  }

  private Map<String, List<String>> scan() {
    Map<String, List<String>> found = new HashMap<>();
    List<String> directories = List.of(layout.backend(), "board", "scripts", "roles", "harness");
    for (String file : repo.filesIn(directories)) {
      if (MARKED.stream().anyMatch(file::endsWith)) {
        MARK.matcher(String.join("\n", repo.linesOf(file)))
            .results()
            .map(mark -> mark.group(1))
            .distinct()
            .forEach(id -> found.computeIfAbsent(id, _ -> new ArrayList<>()).add(file));
      }
    }
    return found;
  }
}
