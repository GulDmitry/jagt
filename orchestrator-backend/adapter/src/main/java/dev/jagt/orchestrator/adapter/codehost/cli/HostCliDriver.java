package dev.jagt.orchestrator.adapter.codehost.cli;

import dev.jagt.orchestrator.adapter.codehost.CodeHostDriver;
import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Problem;
import java.util.List;

/** A code host answered through one CLI: what every such driver says of the CLI itself. */
public abstract class HostCliDriver implements CodeHostDriver {

  /** The CLI every read of this driver goes through. */
  protected abstract HostCli hostCli();

  @Override
  public Answer<String> signedIn(HostSettings host, String hostname) {
    return hostCli().authenticated(hostname);
  }

  @Override
  public List<Problem> problems(HostSettings host) {
    return hostCli().missing(host.selectedBy());
  }
}
