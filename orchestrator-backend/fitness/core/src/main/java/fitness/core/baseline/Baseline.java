package fitness.core.baseline;

import fitness.core.FitnessConfigException;
import fitness.core.Reason;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The item keys a row accepts, one per line in {@code fitness-baselines/<id>.txt} beside the
 * fitness.yml; no key repeats and none is blank.
 */
public record Baseline(Set<String> keys) {

  private static final String DIRECTORY = "fitness-baselines";

  public static Baseline read(Path directory, String id) {
    Path file = directory.resolve(DIRECTORY).resolve(id + ".txt");
    Set<String> keys = new LinkedHashSet<>();
    try {
      for (String line : Files.readAllLines(file)) {
        if (line.isBlank() || !keys.add(line)) {
          throw new FitnessConfigException(Reason.BAD_BASELINE, file + ": " + line);
        }
      }
    } catch (IOException e) {
      throw new FitnessConfigException(Reason.UNREADABLE, file.toString(), e);
    }
    return new Baseline(keys);
  }

  /** Each item the baseline lacks and each key no item matches, or empty when they agree. */
  public Optional<String> drift(String id, List<String> items) {
    Set<String> measured = Set.copyOf(items);
    List<String> introduced = items.stream().filter(item -> !keys.contains(item)).toList();
    List<String> resolved = keys.stream().filter(key -> !measured.contains(key)).sorted().toList();
    if (introduced.isEmpty() && resolved.isEmpty()) {
      return Optional.empty();
    }
    String separator = System.lineSeparator() + "  ";
    StringBuilder text = new StringBuilder(id).append(": items differ from its baseline");
    introduced.forEach(item -> text.append(separator).append("introduced: ").append(item));
    resolved.forEach(
        key -> text.append(separator).append("resolved, delete its baseline line: ").append(key));
    return Optional.of(text.toString());
  }
}
