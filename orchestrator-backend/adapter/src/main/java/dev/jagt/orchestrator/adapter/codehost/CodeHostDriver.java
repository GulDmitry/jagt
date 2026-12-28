package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Problem;
import java.util.List;
import java.util.Set;

/** One kind of code host, answering in jagt's own words: a host's wording stops here. */
public interface CodeHostDriver {

  /** The {@code codeHost} value selecting this driver. */
  String id();

  /** The {@code codeHost} values this driver answers for. */
  default Set<String> kinds() {
    return Set.of(id());
  }

  PipelineDriver pipelines();

  RequestDriver requests();

  /** Whether this driver's account is signed in on {@code hostname}; empty where it cannot say. */
  Answer<String> signedIn(HostSettings host, String hostname);

  /** What this driver needs for {@code host} and does not have, without asking the network. */
  List<Problem> problems(HostSettings host);
}
