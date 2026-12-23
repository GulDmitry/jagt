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

public final class CatchDefaultsFitness implements Fitness {

  private static final Pattern CATCH = Pattern.compile("\\bcatch \\(");
  private static final Pattern RETURNS_DEFAULT =
      Pattern.compile(
          "return\\s+(?:null|true|false|-?\\d[\\w.]*|\"[^\"]*\"|"
              + "(?:List|Set|Map)\\.of\\(\\)|\\w+\\.empty\\w*\\(\\)|"
              + "new (?:ArrayList|HashMap|HashSet|LinkedHashMap)<>\\(\\))\\s*;");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(failures(SourceRoots.mainJavaFiles()));
  }

  static List<String> failures(Stream<Path> files) {
    return files
        .flatMap(file -> CatchBodies.startingWith(file, CATCH, RETURNS_DEFAULT).stream())
        .toList();
  }
}
