package technical.maintainability.modularity;

import com.tngtech.archunit.core.domain.JavaClass;
import dev.jagt.orchestrator.MainClasses;
import dev.jagt.orchestrator.task.observe.Observation;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class ObservationsFitness implements Fitness {

  private static final String OBSERVED = "dev.jagt.orchestrator.flow.TaskMove$Observed";
  private static final String ASSISTANT = "dev.jagt.orchestrator.port.assistant";
  private static final Set<String> TEXT_TYPES =
      Set.of(
          "java.lang.String",
          "java.util.Optional<java.lang.String>",
          "java.util.List<java.lang.String>",
          "tools.jackson.databind.JsonNode");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(failures(MainClasses.CODE));
  }

  static List<String> failures(Collection<JavaClass> classes) {
    return Stream.of(
            textComponents(classes), withoutUnreadVariant(classes), builtFromAssistants(classes))
        .flatMap(items -> items)
        .toList();
  }

  private static Stream<String> textComponents(Collection<JavaClass> classes) {
    return classes.stream()
        .filter(JavaClass::isRecord)
        .filter(type -> type.isAssignableTo(OBSERVED) || type.isAssignableTo(Observation.class))
        .flatMap(type ->
            Arrays.stream(type.reflect().getRecordComponents())
                .filter(component -> TEXT_TYPES.contains(component.getGenericType().getTypeName()))
                .map(component -> type.getSimpleName() + "." + component.getName()))
        .distinct();
  }

  private static Stream<String> withoutUnreadVariant(Collection<JavaClass> classes) {
    return classes.stream()
        .filter(type ->
            type.getRawInterfaces().stream().anyMatch(i -> i.isEquivalentTo(Observation.class)))
        .filter(type -> !type.isEquivalentTo(Observation.Unread.class))
        .filter(type -> !hasUnreadVariant(type.reflect()))
        .map(type -> type.getSimpleName() + " has no unread variant");
  }

  private static boolean hasUnreadVariant(Class<?> type) {
    return type.isSealed()
        && Arrays.stream(type.getPermittedSubclasses())
            .anyMatch(variant -> carriesCause(variant) || hasUnreadVariant(variant));
  }

  private static boolean carriesCause(Class<?> variant) {
    return variant.isRecord()
        && Arrays.stream(variant.getRecordComponents())
            .map(RecordComponent::getType)
            .anyMatch(Observation.Cause.class::equals);
  }

  private static Stream<String> builtFromAssistants(Collection<JavaClass> classes) {
    return classes.stream()
        .filter(type ->
            type.getConstructorCallsFromSelf().stream()
                .anyMatch(call -> call.getTargetOwner().isAssignableTo(Observation.class)))
        .filter(type ->
            type.getDirectDependenciesFromSelf().stream()
                .anyMatch(dependency ->
                    dependency.getTargetClass().getPackageName().startsWith(ASSISTANT)))
        .map(type -> type.getSimpleName() + " builds an observation beside port.assistant");
  }
}
