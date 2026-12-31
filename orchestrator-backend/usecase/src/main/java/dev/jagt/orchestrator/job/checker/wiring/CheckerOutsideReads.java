package dev.jagt.orchestrator.job.checker.wiring;

import dev.jagt.orchestrator.job.checker.CheckerDeployJobs;
import dev.jagt.orchestrator.port.assistant.EnvironmentProbe;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a checker's jobs read outside jagt: the environment's answer and the code host's jobs. */
@Component
@RequiredArgsConstructor
public class CheckerOutsideReads {

  private final EnvironmentProbe probe;
  private final CodeHost codeHost;

  public EnvironmentProbe probe() {
    return probe;
  }

  public CheckerDeployJobs deployJobs() {
    return new CheckerDeployJobs(codeHost);
  }
}
