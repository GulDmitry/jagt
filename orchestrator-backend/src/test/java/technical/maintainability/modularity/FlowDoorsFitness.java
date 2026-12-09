package technical.maintainability.modularity;

import com.tngtech.archunit.lang.ArchRule;
import dev.jagt.orchestrator.ArchItems;
import dev.jagt.orchestrator.MainClasses;
import dev.jagt.orchestrator.NamedClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public final class FlowDoorsFitness implements Fitness {

  private static final String FOLDER = "src/test/java/technical/maintainability/modularity/";

  private static final List<String> DOOR_SOURCES =
      List.of("FlowDoorsFitness", "ReducerDoorRules", "ElsewhereDoorRules");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(
        Stream.concat(
                Stream.concat(ReducerDoorRules.all(), ElsewhereDoorRules.all())
                    .flatMap(FlowDoorsFitness::items),
                namedClassesGone())
            .toList());
  }

  private static Stream<String> items(ArchRule rule) {
    return ArchItems.of(rule, MainClasses.CODE).items().stream();
  }

  private static Stream<String> namedClassesGone() {
    return DOOR_SOURCES.stream()
        .map(file -> Path.of(FOLDER + file + ".java"))
        .flatMap(source -> NamedClasses.in(source).stream())
        .distinct()
        .filter(name -> !MainClasses.CODE.contain(name))
        .map(name -> "the door names a class that is gone: " + name);
  }
}
