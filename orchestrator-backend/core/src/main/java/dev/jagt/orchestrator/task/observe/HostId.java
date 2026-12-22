package dev.jagt.orchestrator.task.observe;

/** An id the code host gave: a thread, a note, a commit or a job. */
public record HostId(String value) {

  public HostId {
    if (value.isBlank()) {
      throw new IllegalArgumentException("a host id is never blank");
    }
  }
}
