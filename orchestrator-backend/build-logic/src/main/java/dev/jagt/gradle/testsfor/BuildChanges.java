package dev.jagt.gradle.testsfor;

import static dev.jagt.gradle.testsfor.Layout.like;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class BuildChanges {

  private static final String PACKAGE_JSON = "package.json";

  private final Repo repo;
  private final Selection selection;
  private final IncludedBuilds builds;
  private final Layout layout;
  private Set<String> buildNames;

  BuildChanges(Repo repo, Layout layout, Selection selection) {
    this.repo = repo;
    this.layout = layout;
    this.selection = selection;
    this.builds = new IncludedBuilds(repo, layout);
  }

  void take(String path) {
    builds.names().stream()
        .filter(name -> builds.holds(name, path))
        .forEach(selection.builds()::add);
    for (String file : repo.filesIn(List.of("*" + PACKAGE_JSON))) {
      Path directory = Path.of(file).getParent();
      if (file.endsWith("/" + PACKAGE_JSON) && path.startsWith(directory + "/")) {
        selection.npmDirectories().add(directory.toString());
      }
    }
  }

  boolean isNamedInBuildFiles(String path) {
    if (buildNames == null) {
      buildNames = new HashSet<>();
      for (String file : repo.filesIn(List.of(layout.inBackend("")))) {
        if (like(file, "*.gradle", "*.properties", "*.toml")) {
          buildNames.addAll(Names.in(String.join("\n", repo.linesOf(file))));
        }
      }
    }
    return buildNames.contains(path) || buildNames.contains(Path.of(path).getFileName().toString());
  }

  boolean isWholeSuite(String path) {
    return like(path, "*.gradle", "*/gradle/*")
        || builds.names().stream()
            .anyMatch(name -> builds.isPluginBuild(name) && builds.holds(name, path));
  }
}
