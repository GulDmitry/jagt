package technical.maintainability.analysability;

import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class JobRunCatchFitness implements Fitness {

  private static final Pattern BACKGROUND_JOB =
      Pattern.compile("(?s)\\bclass\\s+\\w+[^{;]*\\bimplements\\b[^{;]*\\bBackgroundJob\\b");
  private static final Pattern CATCH = Pattern.compile("\\bcatch \\(");
  private static final Pattern RETHROWS = Pattern.compile("\\bthrow\\b");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(failures(SourceRoots.mainJavaFiles()));
  }

  static List<String> failures(Stream<Path> files) {
    return files
        .filter(file -> BACKGROUND_JOB.matcher(SourceRoots.read(file)).find())
        .flatMap(file -> CatchBodies.without(file, CATCH, RETHROWS).stream())
        .toList();
  }
}
