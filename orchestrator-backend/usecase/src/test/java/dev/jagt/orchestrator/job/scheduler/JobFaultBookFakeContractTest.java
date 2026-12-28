package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.util.Optional;

class JobFaultBookFakeContractTest extends JobFaultBookContractTest {

  private final FakeJobFaults faults = new FakeJobFaults();

  @Override
  JobFaults faults() {
    return faults;
  }

  @Override
  Optional<String> causeOfRun(Runnable run) {
    run.run();
    return faults.causes().stream().findFirst();
  }
}
