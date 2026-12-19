package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import java.util.List;

/** The request reads and writes of one kind of code host, in jagt's own words. */
public interface RequestDriver {

  Answer<String> closeRequest(HostSettings host, String requestUrl);

  Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft);

  Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch);

  /**
   * The newest note's id of each unresolved thread of the request not answered last by the account
   * the host's CLI acts as.
   */
  Answer<List<String>> unresolvedNotes(HostSettings host, String requestUrl);

  /** Every note's id of each thread the host reports resolved. */
  Answer<List<String>> resolvedNotes(HostSettings host, String requestUrl);

  Answer<String> requestFingerprint(HostSettings host, String requestUrl);
}
