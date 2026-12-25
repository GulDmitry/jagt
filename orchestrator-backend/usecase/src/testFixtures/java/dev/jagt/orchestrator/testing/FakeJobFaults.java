package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.PortFailure;
import java.util.ArrayList;
import java.util.List;

public final class FakeJobFaults implements JobFaults {

  private final List<String> causes = new ArrayList<>();
  private final List<String> summaries = new ArrayList<>();

  public List<String> summaries() {
    return List.copyOf(summaries);
  }

  @Override
  public void reported(String summary) {
    summaries.add(summary);
  }

  public List<String> causes() {
    return List.copyOf(causes);
  }

  @Override
  public void faulted(String cause) {
    causes.add(cause);
  }

  @Override
  public void isolated(String subject, String effect, Runnable work) {
    try {
      work.run();
    } catch (PortFailure failed) {
      causes.add(failed.getMessage());
    }
  }

  @Override
  public Runnable carry(Runnable work) {
    return work;
  }
}
