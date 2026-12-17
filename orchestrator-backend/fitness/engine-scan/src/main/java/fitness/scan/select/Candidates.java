package fitness.scan.select;

import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Project;
import fitness.core.Reason;
import fitness.core.run.SourceRoots;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Candidates {

  public static final String TRACKED = "tracked";

  private static final Set<String> BUILD_OUTPUT = Set.of("build", "bin", ".gradle");
  private static final String ALL_JAVA = "**/*.java";

  private Candidates() {}

  public static List<Path> of(FitnessFunction function, Project project) {
    List<Path> selected = selected(function, project);
    if (!(function.selectors().get("except") instanceof String except)) {
      return selected;
    }
    List<PathMatcher> excluded =
        Glob.split(except).stream()
            .map(each -> FileSystems.getDefault().getPathMatcher("glob:" + each))
            .toList();
    return selected.stream()
        .filter(
            path -> excluded.stream().noneMatch(m -> m.matches(project.root().relativize(path))))
        .toList();
  }

  private static List<Path> selected(FitnessFunction function, Project project) {
    boolean directories = "directory".equals(function.selectors().get("kind"));
    String glob = (String) function.selectors().get("glob");
    Object set = function.selectors().get("set");
    if (TRACKED.equals(set)) {
      List<Path> tracked = Tracked.files(project.root());
      return glob == null ? tracked : globbed(tracked, project, glob);
    }
    return set == null
        ? untied(function, project, glob, directories)
        : inSourceSet(project, (String) set, glob, directories);
  }

  private static List<Path> untied(
      FitnessFunction function, Project project, String glob, boolean directories) {
    if (glob == null) {
      throw new FitnessConfigException(Reason.MISSING_KEY, function.id() + ".glob");
    }
    Set<Path> found = new LinkedHashSet<>();
    for (String each : Glob.split(glob)) {
      found.addAll(matching(project.root(), each, directories));
    }
    return List.copyOf(found);
  }

  private static List<Path> inSourceSet(
      Project project, String set, String glob, boolean directories) {
    Set<Path> found = new LinkedHashSet<>();
    for (Path root : SourceRoots.of(project, set)) {
      for (String each : Glob.split(glob == null ? ALL_JAVA : glob)) {
        found.addAll(matching(root, each, directories));
      }
    }
    return List.copyOf(found);
  }

  private static List<Path> globbed(List<Path> tracked, Project project, String globs) {
    List<Glob> compiled =
        Glob.split(globs).stream().map(each -> Glob.of(project.root(), each)).toList();
    return tracked.stream()
        .filter(path ->
            compiled.stream()
                .anyMatch(glob ->
                    path.startsWith(glob.base())
                        && glob.matches(
                            glob.base().relativize(path).toString().replace('\\', '/'))))
        .toList();
  }

  private static List<Path> matching(Path root, String glob, boolean directories) {
    if (Glob.isLiteral(glob)) {
      Path path = root.resolve(glob).normalize();
      return Files.exists(path) && Files.isDirectory(path) == directories
          ? List.of(path)
          : List.of();
    }
    Glob compiled = Glob.of(root, glob);
    return walk(compiled.base()).stream()
        .filter(path -> Files.isDirectory(path) == directories)
        .filter(path ->
            compiled.matches(compiled.base().relativize(path).toString().replace('\\', '/')))
        .toList();
  }

  private static List<Path> walk(Path base) {
    List<Path> found = new ArrayList<>();
    try {
      Files.walkFileTree(
          base,
          new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
              if (!dir.equals(base) && BUILD_OUTPUT.contains(dir.getFileName().toString())) {
                return FileVisitResult.SKIP_SUBTREE;
              }
              if (!dir.equals(base)) {
                found.add(dir);
              }
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
              found.add(file);
              return FileVisitResult.CONTINUE;
            }
          });
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk " + base, e);
    }
    return found;
  }
}
