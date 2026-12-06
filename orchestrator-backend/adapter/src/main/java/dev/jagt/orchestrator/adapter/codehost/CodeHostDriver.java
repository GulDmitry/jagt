package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.host.Problem;
import java.util.List;

/** One kind of code host, answering in jagt's own words: a host's wording stops here. */
public interface CodeHostDriver {

  /** The {@code codeHost} value selecting this driver. */
  String id();

  PipelineDriver pipelines();

  RequestDriver requests();

  /** What this driver needs for {@code host} and does not have, without asking the network. */
  List<Problem> problems(HostSettings host);
}
