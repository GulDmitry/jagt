package dev.jagt.orchestrator.job.refine.source;

/**
 * One item a source recorded: when, on which task, and what it said; {@code ref} is the commit the
 * record named, blank where it named none.
 */
public record RefineItem(String source, long at, String task, String subject, String ref) {

  public RefineItem {
    ref = ref == null ? "" : ref;
  }
}
