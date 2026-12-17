package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;

public record TestProbedTaskBuilder(List<Probe> probes) {

  public static TestProbedTaskBuilder probedTask(List<Probe> probes) {
    return new TestProbedTaskBuilder(probes);
  }

  public TaskState build() {
    return TaskStateBuilder.of(null, null, TaskStatus.VERIFYING)
        .repos(List.of(TaskRepo.of("proj", "/wt"), TaskRepo.of("front", "/wt-front")))
        .gate(gb -> gb.probes(probes))
        .build();
  }
}
