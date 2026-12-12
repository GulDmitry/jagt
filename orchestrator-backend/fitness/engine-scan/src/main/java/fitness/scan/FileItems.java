package fitness.scan;

import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Project;
import fitness.core.Reason;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

final class FileItems {

  private static final String LINE = "line";
  private static final String MATCH = "match";

  private FileItems() {}

  static List<String> of(
      FitnessFunction function, Project project, List<Path> files, @Nullable Pattern regex) {
    String per = String.valueOf(function.selectors().getOrDefault("per", "file"));
    List<String> items = new ArrayList<>();
    for (Path path : files) {
      items.addAll(itemsOf(function, project, path, per, regex));
    }
    return items;
  }

  private static List<String> itemsOf(
      FitnessFunction function, Project project, Path path, String per, @Nullable Pattern regex) {
    if (LINE.equals(per) || MATCH.equals(per)) {
      if (regex == null) {
        throw new FitnessConfigException(Reason.MISSING_KEY, function.id() + ".regex");
      }
      return LINE.equals(per) ? lines(project, path, regex) : matches(path, regex);
    }
    if (regex != null && !regex.matcher(Sources.read(path)).find()) {
      return List.of();
    }
    return List.of(
        "name".equals(per) ? path.getFileName().toString() : Sources.relative(project, path));
  }

  private static List<String> lines(Project project, Path path, Pattern regex) {
    return Sources.read(path)
        .lines()
        .filter(line -> regex.matcher(line).find())
        .map(line -> Sources.relative(project, path) + " " + line.trim())
        .toList();
  }

  private static List<String> matches(Path path, Pattern regex) {
    Matcher matcher = regex.matcher(Sources.read(path));
    List<String> found = new ArrayList<>();
    while (matcher.find()) {
      found.add(matcher.group(1));
    }
    return found;
  }
}
