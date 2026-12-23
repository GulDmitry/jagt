package dev.jagt.orchestrator.task.deploy;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import dev.jagt.orchestrator.task.text.Blank;
import dev.jagt.orchestrator.task.text.ListTail;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** What the host's checks last said, on which commit, and the re-runs they earned. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Builder(toBuilder = true)
public record Checks(
    // The host's own wording for the checks, unparsed. Null = never read.
    @Nullable String pipelineStatus,
    // The reads running that could not list them, newest last; any = the word above is an older
    // round's.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<ChecksUnread> checksUnread,
    // The pushed commit the stored checks and approval were read on; null = a read that named
    // none.
    @Nullable String checksTip,
    // The newest pushed commit a read saw. Null = none yet, and the stored reads stand as they
    // are.
    @Nullable String headTip,
    // The re-runs of a pipeline that died on infrastructure: the ones sent, and at most one still
    // armed.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<InfraRetry> infraRetries,
    // The pipeline of the request's head as the host listed it; null = none listed yet.
    @Nullable String pipelineUrl,
    // The checks the session shipped without running, because a local one was blocked and no
    // pipeline covers it; kept across a reset, ended by a green read or a deploy.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> unverified,
    // The request's unresolved threads as the last listed read counted them; null = never read.
    @Nullable Integer unresolvedThreads) {

  public Checks {
    checksUnread = checksUnread == null ? List.of() : List.copyOf(checksUnread);
    infraRetries = infraRetries == null ? List.of() : List.copyOf(infraRetries);
    unverified = unverified == null ? List.of() : List.copyOf(unverified);
  }

  public Checks withChecksRead(String hostStatus, @Nullable String tip) {
    return new Checks(
        hostStatus,
        List.of(),
        Blank.toNull(tip),
        headTip,
        infraRetries,
        pipelineUrl,
        unverified,
        unresolvedThreads);
  }

  public Checks withPipelineUrl(@Nullable String url) {
    String listed = Blank.toNull(url);
    return listed == null || listed.equals(pipelineUrl)
        ? this
        : new Checks(
            pipelineStatus,
            checksUnread,
            checksTip,
            headTip,
            infraRetries,
            listed,
            unverified,
            unresolvedThreads);
  }

  public Checks withHead(@Nullable String tip) {
    String head = Blank.toNull(tip);
    return head == null || head.equals(headTip)
        ? this
        : new Checks(
            pipelineStatus,
            checksUnread,
            checksTip,
            head,
            infraRetries,
            pipelineUrl,
            unverified,
            unresolvedThreads);
  }

  public Checks withChecksUnread(ChecksUnread read) {
    List<ChecksUnread> running = new ArrayList<>(checksUnread);
    running.add(read);
    return new Checks(
        pipelineStatus,
        ListTail.last(running, ChecksUnread.CEILING),
        checksTip,
        headTip,
        infraRetries,
        pipelineUrl,
        unverified,
        unresolvedThreads);
  }

  public Checks withChecksReset() {
    return new Checks(null, List.of(), null, headTip, infraRetries, null, unverified, null);
  }

  public Checks withInfraRetries(List<InfraRetry> retries) {
    return toBuilder().infraRetries(retries).build();
  }

  public Checks withUnverified(@Nullable List<String> names) {
    return names == null
        ? this
        : new Checks(
            pipelineStatus,
            checksUnread,
            checksTip,
            headTip,
            infraRetries,
            pipelineUrl,
            names,
            unresolvedThreads);
  }

  public Checks withUnresolvedThreads(int count) {
    return new Checks(
        pipelineStatus,
        checksUnread,
        checksTip,
        headTip,
        infraRetries,
        pipelineUrl,
        unverified,
        count);
  }

  /** Whether the last listed read counted no unresolved thread; never read is not resolved. */
  public boolean resolved() {
    return unresolvedThreads != null && unresolvedThreads == 0;
  }

  /**
   * The host's approval of the request's current head; null where it was read on another or none.
   */
  public @Nullable Boolean approvedRead(@Nullable Boolean approved) {
    return readsStaleOn(checksTip) ? null : approved;
  }

  public @Nullable String read() {
    return readsStaleOn(checksTip) ? null : pipelineStatus;
  }

  public boolean readsStaleOn(@Nullable String tip) {
    return headTip != null && !headTip.equals(Blank.toNull(tip));
  }

  public boolean unread() {
    return !checksUnread.isEmpty();
  }
}
