package technical.maintainability.analysability;

import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.StatusSets;
import dev.jagt.orchestrator.task.TaskStatus;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class StatusPredicateAliasesFitness implements Fitness {

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Map<Set<TaskStatus>, List<String>> bySet =
        Stream.of(
                StandInStatuses.class,
                HandOverStatuses.class,
                ReportLandings.class,
                StageStatuses.class,
                StatusSets.class)
            .flatMap(holder -> Arrays.stream(holder.getDeclaredMethods()))
            .filter(StatusPredicateAliasesFitness::isStatusPredicate)
            .collect(
                Collectors.groupingBy(
                    StatusPredicateAliasesFitness::accepted,
                    Collectors.mapping(Method::getName, Collectors.toList())));
    return Measurement.of(
        bySet.entrySet().stream()
            .filter(entry -> entry.getValue().size() > 1)
            .map(entry -> new TreeSet<>(entry.getValue()) + " accept " + entry.getKey())
            .toList());
  }

  private static boolean isStatusPredicate(Method method) {
    return Modifier.isPublic(method.getModifiers())
        && Modifier.isStatic(method.getModifiers())
        && method.getReturnType() == boolean.class
        && Arrays.equals(method.getParameterTypes(), new Class<?>[] {TaskStatus.class});
  }

  private static Set<TaskStatus> accepted(Method method) {
    Set<TaskStatus> accepted = EnumSet.noneOf(TaskStatus.class);
    for (TaskStatus status : TaskStatus.values()) {
      if (accepts(method, status)) {
        accepted.add(status);
      }
    }
    return accepted;
  }

  private static boolean accepts(Method method, TaskStatus status) {
    try {
      return (boolean) method.invoke(null, status);
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new IllegalStateException("status predicate unreadable: " + method.getName(), e);
    }
  }
}
