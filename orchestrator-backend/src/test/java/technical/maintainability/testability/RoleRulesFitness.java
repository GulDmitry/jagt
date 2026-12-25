package technical.maintainability.testability;

import dev.jagt.orchestrator.job.refine.change.ProvenChange;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Premise;
import dev.jagt.orchestrator.protocol.Blocked;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.turn.AgentReport;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

public final class RoleRulesFitness implements Fitness {

  private static final List<String> TEXTS = List.of("brief.md.dist", "cases.md.dist");

  private static final Map<String, List<Class<?>>> REPLIES =
      Map.of(
          "session", List.of(Reported.class, Blocked.class, AgentReport.class, TaskStatus.class),
          "acceptance", List.of(AcceptanceVerdict.class, AcceptanceVerdict.Row.class),
          "code-reviewer", List.of(Finding.class, Finding.Severity.class),
          "triage", List.of(StopTriage.class, Premise.class),
          "refine", List.of(ProvenChange.class));

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path roles = Objects.requireNonNull(project.root().getParent()).resolve("roles");
    List<String> unruled = new ArrayList<>();
    REPLIES.forEach((role, replies) -> unruled.addAll(unruledOf(roles.resolve(role), replies)));
    return Measurement.of(unruled);
  }

  private static List<String> unruledOf(Path role, List<Class<?>> replies) {
    Set<String> named = namesOf(replies);
    List<String> unruled = new ArrayList<>();
    for (String text : TEXTS) {
      Path file = role.resolve(text);
      if (Files.exists(file)) {
        List<String> lines = MasterRulesFitness.lines(file);
        named.addAll(MasterRulesFitness.pressIds(lines));
        unruled.addAll(MasterRulesFitness.unruled(role.getFileName() + "/" + text, lines, named));
      }
    }
    return unruled;
  }

  static Set<String> namesOf(List<Class<?>> replies) {
    Set<String> names = new HashSet<>();
    for (Class<?> reply : replies) {
      Stream.ofNullable(reply.getRecordComponents())
          .flatMap(Stream::of)
          .map(RecordComponent::getName)
          .forEach(names::add);
      Stream.ofNullable(reply.getEnumConstants())
          .flatMap(Stream::of)
          .map(Object::toString)
          .forEach(constant -> {
            names.add(constant);
            names.add(constant.toLowerCase(Locale.ROOT));
          });
    }
    return names;
  }
}
