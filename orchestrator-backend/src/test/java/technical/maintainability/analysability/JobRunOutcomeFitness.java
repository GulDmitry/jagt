package technical.maintainability.analysability;

import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class JobRunOutcomeFitness implements Fitness {

  private static final Pattern BACKGROUND_JOB =
      Pattern.compile("(?s)\\bclass\\s+\\w+[^{;]*\\bimplements\\b[^{;]*\\bBackgroundJob\\b");
  private static final Pattern CATCH = Pattern.compile("\\bcatch \\(");
  private static final Pattern RETHROWS = Pattern.compile("\\bthrow\\b");
  private static final Pattern VOID_RUN = Pattern.compile("\\bvoid\\s+run\\s*\\(\\s*\\)");
  private static final Pattern OWN_ERROR_LOG =
      Pattern.compile("\\.atError\\(\\)|\\blog\\.error\\(");
  private static final Pattern OWN_FAULT_BOOKING = Pattern.compile("(?<!JobOutcome)\\.faulted\\(");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(failures(SourceRoots.mainJavaFiles()));
  }

  static List<String> failures(Stream<Path> files) {
    return files
        .filter(file -> BACKGROUND_JOB.matcher(SourceRoots.read(file)).find())
        .flatMap(file -> breaches(file).stream())
        .toList();
  }

  private static List<String> breaches(Path file) {
    List<String> found = new ArrayList<>(CatchBodies.without(file, CATCH, RETHROWS));
    List<String> lines = SourceRoots.read(file).lines().toList();
    for (int at = 0; at < lines.size(); at++) {
      String line = lines.get(at);
      if (VOID_RUN.matcher(line).find()
          || OWN_ERROR_LOG.matcher(line).find()
          || OWN_FAULT_BOOKING.matcher(line).find()) {
        found.add(file + ":" + (at + 1));
      }
    }
    return found;
  }
}
