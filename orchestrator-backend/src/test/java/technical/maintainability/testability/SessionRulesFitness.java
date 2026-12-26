package technical.maintainability.testability;

import dev.jagt.orchestrator.protocol.Blocked;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.List;
import java.util.Objects;

public final class SessionRulesFitness implements Fitness {

  static final List<Class<?>> REPLY =
      List.of(Reported.class, Blocked.class, AgentReport.class, TaskStatus.class);

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    var session = Objects.requireNonNull(project.root().getParent()).resolve("roles/session");
    return Measurement.of(RoleRulesFitness.unruledOf(session, REPLY));
  }
}
