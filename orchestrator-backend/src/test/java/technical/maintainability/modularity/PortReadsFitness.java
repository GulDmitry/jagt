package technical.maintainability.modularity;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import dev.jagt.orchestrator.MainClasses;
import dev.jagt.orchestrator.port.assistant.Answer;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;

public final class PortReadsFitness implements Fitness {

  private static final String PORTS = "dev.jagt.orchestrator.port";

  private static final Set<String> UNTYPED_ANSWERS =
      Set.of(
          boolean.class.getName(),
          int.class.getName(),
          long.class.getName(),
          double.class.getName(),
          Optional.class.getName(),
          OptionalInt.class.getName(),
          OptionalLong.class.getName(),
          OptionalDouble.class.getName());

  private static final Set<Class<?>> CONTAINERS = Set.of(Collection.class, Map.class);

  private static final Set<String> UNTYPED_CARRIERS = Set.of(Answer.class.getName());

  private static final Set<String> NO_READ_PORTS =
      Set.of(
          "TaskStore",
          "ShipReadiness",
          "TrackerWorkflow",
          "RequestlessShip",
          "StartupCheck",
          "Supervisor",
          "TerminalDriver",
          "EditorDriver",
          "AgentRuntime",
          "AgentFiles",
          "AgentWords",
          "AgentScreen",
          "AgentLaunch",
          "ToolGateEnvelope",
          "ChannelDriver",
          "CodeHostCommands",
          "BuildTools",
          "WorktreeContainers",
          "Specs",
          "FlowRunner",
          "ScenarioReach",
          "ShellEscapeReach",
          "Reach",
          "RequiredMcpServers",
          "RoundReviewer",
          "RoutingAssistant",
          "CommandAssistant",
          "CheckerReader",
          "WindowInput",
          "TaskWindows",
          "HostMachine",
          "EnvironmentProbe");

  private static final Set<String> NOT_A_READ =
      Set.of(
          "AgentProvisioning.admit",
          "AgentTranscript.cacheExpires",
          "AgentTranscript.pastCacheLifetime",
          "AgentTranscript.readsWhatTheHumanTyped",
          "CodeHost.closeRequest",
          "CodeHost.labelRequest",
          "CodeHost.openRequest",
          "HostPipelines.retryFailed",
          "RequestNotes.post",
          "TrackerAssistant.write");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(
        failures(
            MainClasses.CODE.stream()
                .filter(type -> type.getPackageName().startsWith(PORTS))
                .toList()));
  }

  static List<String> failures(Collection<JavaClass> ports) {
    return ports.stream()
        .filter(JavaClass::isInterface)
        .filter(type -> !NO_READ_PORTS.contains(type.getSimpleName()))
        .flatMap(type -> type.getMethods().stream())
        .filter(method -> !method.getModifiers().contains(JavaModifier.STATIC))
        .filter(method ->
            !NOT_A_READ.contains(method.getOwner().getSimpleName() + "." + method.getName()))
        .filter(PortReadsFitness::answersUntyped)
        .map(JavaMethod::getFullName)
        .toList();
  }

  private static boolean answersUntyped(JavaMethod method) {
    JavaClass answer = method.getRawReturnType();
    return UNTYPED_ANSWERS.contains(answer.getName())
        || answer.isEnum()
        || UNTYPED_CARRIERS.contains(answer.getName())
        || CONTAINERS.stream().anyMatch(answer::isAssignableTo);
  }
}
