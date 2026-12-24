package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.host.Supervisor;
import java.nio.file.Path;

public class FakeSupervisor implements Supervisor {

  private static final String STAGED_PREFIX = "jagt-run";

  private boolean installed;

  @Override
  public boolean present() {
    return true;
  }

  @Override
  public Supervision install(Path stagedJar) {
    if (!stagedJar.getFileName().toString().startsWith(STAGED_PREFIX)) {
      return new Supervision.Refused(stagedJar + " is not a staged jar");
    }
    installed = true;
    return new Supervision.Handover("installed " + stagedJar);
  }

  @Override
  public Supervision restart() {
    return installed
        ? new Supervision.Done("restarting")
        : new Supervision.Refused("nothing is installed");
  }
}
