package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.List;

/** The request reads and writes of one kind of code host, in jagt's own words. */
public interface RequestDriver {

  Answer<String> closeRequest(HostSettings host, String requestUrl);

  /**
   * Adds {@code labels} to the request, none removed; a host that sets none answers unavailable.
   */
  default Answer<String> labelRequest(HostSettings host, String requestUrl, List<String> labels) {
    return Answer.unavailable();
  }

  Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft);

  Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch);

  /** The unresolved threads of the request, as {@code CodeHost.openThreads} words them. */
  Answer<OpenThreads> openThreads(HostSettings host, String requestUrl);

  /** Every note's id of each thread the host reports resolved. */
  Answer<List<String>> resolvedNotes(HostSettings host, String requestUrl);

  Answer<String> requestFingerprint(HostSettings host, String requestUrl);

  /** The request's title as the host shows it; a host that reads none answers unavailable. */
  default Answer<String> requestTitle(HostSettings host, String requestUrl) {
    return Answer.unavailable();
  }

  /** The request's open threads and head commit as the host's own ids name them. */
  RoundIds roundIds(HostSettings host, String requestUrl);
}
