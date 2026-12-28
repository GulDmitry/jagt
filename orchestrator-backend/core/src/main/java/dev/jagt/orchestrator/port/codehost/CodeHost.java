package dev.jagt.orchestrator.port.codehost;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * jagt's code-host writes, the re-run of a pipeline's failed jobs, the opening and the closing of a
 * request, and its reads: why they failed, what ran on a commit or after it, and which notes of a
 * request still await an answer. {@code project} is the key in {@code jagt.yml} whose code host
 * answers.
 */
public interface CodeHost extends HostPipelines {

  /**
   * Closes the open request at {@code requestUrl} unmerged, where it is on the host the repository
   * at {@code remoteUrl} lives on; the failure carries the host's or the tool's own words for a
   * refusal, or says the address is on no such host.
   */
  Answer<String> closeRequest(String project, @Nullable String remoteUrl, String requestUrl);

  /**
   * Adds {@code labels} to the request at {@code requestUrl}, those it has kept; an empty answer
   * with no failure where the host sets no labels, its failure where it refused.
   */
  Answer<String> labelRequest(String project, String requestUrl, List<String> labels);

  /**
   * The address of the one open request from {@code draft.branch()}, opened where none is; an empty
   * answer with no failure where the host opens no request.
   */
  Answer<String> openRequest(String project, String remoteUrl, RequestDraft draft);

  /**
   * The address of the open request from {@code branch}, an empty string where none is open; {@code
   * Gone} where the host cannot say, {@code Unreadable} or {@code Refused} where the read failed.
   */
  Reading<String> openRequestOf(String project, String remoteUrl, String branch);

  /**
   * The unresolved threads of the request at {@code requestUrl} as the host reads them: the id of
   * the newest note of each whose newest note is not by the account the host's CLI acts as, or
   * which opens with the AI line ({@code AiLine}) whoever posted it, and the text of the oldest
   * {@code OpenThreads.MAX_LISTED} of them with their total. None unresolved, or a host that reads
   * no threads, is {@code OpenThreads.NONE}.
   */
  Reading<OpenThreads> openThreads(String project, String requestUrl);

  /**
   * The host's id of every note, the first and the newest included, of each thread of the request
   * at {@code requestUrl} that the host reports resolved. A thread the host does not report
   * resolved, whoever wrote last, has none listed; an empty list is also what a host that reads no
   * threads answers. A read the host refused for its credential is {@code Refused}, one that failed
   * {@code Unreadable}, a host that gives none {@code Gone}.
   */
  Reading<List<String>> resolvedNotes(String project, String requestUrl);

  /**
   * What the host shows of the request at {@code requestUrl} without a model: its state, head
   * commit, checks and reviews, equal between two reads only where none of them changed. Empty
   * facts where the host gives none.
   */
  Reading<String> requestFingerprint(String project, String requestUrl);

  /** The title the host shows for the request at {@code requestUrl}; none is {@code Gone}. */
  Reading<String> requestTitle(String project, String requestUrl);

  /**
   * The round of the request at {@code requestUrl} as the host names it: open threads with their
   * newest notes, the head commit and, where {@code pipelineUrl} is not blank, the failing jobs of
   * that pipeline; unread, naming the cause, wherever a part could not be read in full.
   */
  RoundIds roundIds(String project, String requestUrl, String pipelineUrl);
}
