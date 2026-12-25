package technical.maintainability.testability;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class ScenarioIds {

  private static final Pattern TITLE = Pattern.compile("(?m)^#### Scenario: (.+?)\\s*$");
  private static final Pattern OTHER = Pattern.compile("[^a-z0-9]+");
  private static final Pattern EDGE_DASH = Pattern.compile("^-|-$");

  private ScenarioIds() {}

  public static String slug(String title) {
    String dashed = OTHER.matcher(title.toLowerCase(Locale.ROOT)).replaceAll("-");
    return EDGE_DASH.matcher(dashed).replaceAll("");
  }

  public static List<String> idsIn(String capability, String specText) {
    Matcher title = TITLE.matcher(specText);
    return title.results().map(found -> capability + "/" + slug(found.group(1))).toList();
  }

  static Set<String> known(Path repository) {
    return idsUnder(repository.resolve("openspec/specs"));
  }

  /** The ids of the specs and of the scenarios an open change adds, which a ship folds in. */
  static Set<String> knownWithOpenChanges(Path repository) {
    Set<String> ids = new TreeSet<>(known(repository));
    Path changes = repository.resolve("openspec/changes");
    if (!Files.isDirectory(changes)) {
      return ids;
    }
    try (Stream<Path> open = Files.list(changes)) {
      for (Path change : open.toList()) {
        if (!"archive".equals(change.getFileName().toString())
            && Files.isDirectory(change.resolve("specs"))) {
          ids.addAll(idsUnder(change.resolve("specs")));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read the changes under " + changes, e);
    }
    return ids;
  }

  private static Set<String> idsUnder(Path specs) {
    Set<String> ids = new TreeSet<>();
    try (Stream<Path> capabilities = Files.list(specs)) {
      for (Path capability : capabilities.toList()) {
        Path spec = capability.resolve("spec.md");
        if (Files.isRegularFile(spec)) {
          ids.addAll(idsIn(capability.getFileName().toString(), Files.readString(spec)));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read the specs under " + specs, e);
    }
    return ids;
  }
}
