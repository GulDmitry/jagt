package technical.maintainability.analysability;

import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import dev.jagt.orchestrator.MainClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.context.event.EventListener;

public final class ThreadStartsFitness implements Fitness {

  private static final String JOB = "dev.jagt.orchestrator.job.ScheduledJob";
  private static final String THREAD = "java.lang.Thread";
  private static final String EXECUTORS = "java.util.concurrent.Executors";

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(startedOutsideJobsAndListeners(MainClasses.CODE.stream()));
  }

  static List<String> startedOutsideJobsAndListeners(Stream<JavaClass> classes) {
    return classes
        .filter(type -> !startsWork(type))
        .flatMap(ThreadStartsFitness::starts)
        .sorted()
        .toList();
  }

  private static boolean startsWork(JavaClass type) {
    return type.isAssignableTo(JOB)
        || type.getMethods().stream()
            .anyMatch(method -> method.isAnnotatedWith(EventListener.class));
  }

  private static Stream<String> starts(JavaClass type) {
    return Stream.concat(
            type.getMethodCallsFromSelf().stream().filter(ThreadStartsFitness::startsByMethod),
            type.getConstructorCallsFromSelf().stream()
                .filter(call -> THREAD.equals(call.getTargetOwner().getName())))
        .map(call ->
            type.getName()
                + "."
                + call.getOrigin().getName()
                + " starts a thread through "
                + call.getTargetOwner().getSimpleName()
                + "."
                + call.getName());
  }

  private static boolean startsByMethod(JavaCall<?> call) {
    String owner = call.getTargetOwner().getName();
    String name = call.getName();
    return THREAD.equals(owner)
        ? startsOnThread(name)
        : EXECUTORS.equals(owner) && name.startsWith("new");
  }

  private static boolean startsOnThread(String name) {
    return "start".equals(name) || name.startsWith("of") || name.startsWith("startVirtual");
  }
}
