package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import java.util.List;

public record TestDeclinedDeployBuilder() {

  public static TestDeclinedDeployBuilder declinedDeploy() {
    return new TestDeclinedDeployBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
        .standing(sb ->
            sb.report(AgentReport.NO_CHANGES)
                .message("the list is sorted by name, as the ticket says"))
        .build()
        .withWork(w ->
            w.withDeployment(
                new Deployment(
                    1,
                    List.of(Deployment.Target.of("proj", "dev").withMerge("0123456789abcdef")),
                    1,
                    "digest")))
        .withWork(w ->
            w.withRole(
                Checkers.ACCEPTANCE,
                RoleRecord.defaults().withRound("digest", "- list is sorted")));
  }
}
