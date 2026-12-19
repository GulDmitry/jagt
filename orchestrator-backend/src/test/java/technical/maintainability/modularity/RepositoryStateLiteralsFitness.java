package technical.maintainability.modularity;

import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class RepositoryStateLiteralsFitness implements Fitness {

  private static final Path BUILD_LOGIC = Path.of("build-logic", "src");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(
        failures(Stream.concat(SourceRoots.javaFiles(), SourceRoots.javaFilesUnder(BUILD_LOGIC))));
  }

  static List<String> failures(Stream<Path> files) {
    List<CommitLiterals.Hit> hits = files.flatMap(CommitLiterals::in).toList();
    Set<String> commits =
        CommitObjects.resolving(hits.stream().map(CommitLiterals.Hit::hash).distinct().toList());
    return hits.stream()
        .filter(hit -> commits.contains(hit.hash()))
        .map(hit ->
            hit.file()
                + " holds the commit "
                + hit.hash()
                + " as a string literal: read the state where it lives")
        .toList();
  }
}
