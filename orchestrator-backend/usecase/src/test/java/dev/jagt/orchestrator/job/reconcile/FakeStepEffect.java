package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import java.util.ArrayList;
import java.util.List;

public final class FakeStepEffect implements StepEffect {

  private final ProgressStep step;
  private final List<String> ran = new ArrayList<>();

  public FakeStepEffect(ProgressStep step) {
    this.step = step;
  }

  @Override
  public ProgressStep step() {
    return step;
  }

  @Override
  public void rerun(String taskId) {
    ran.add("rerun " + taskId);
  }

  @Override
  public void repeated(String taskId) {
    ran.add("repeated " + taskId);
  }

  @Override
  public void retry(String taskId) {
    ran.add("retry " + taskId);
  }

  @Override
  public void restart(String taskId) {
    ran.add("restart " + taskId);
  }

  public List<String> ran() {
    return List.copyOf(ran);
  }
}
