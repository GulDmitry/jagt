package dev.jagt.orchestrator.job.refine.proposal;

/**
 * An item the role named a class and a kind for, as the class's ledger keeps it; {@code ref} as in
 * {@code RefineItem}, blank in an entry written before it existed.
 */
public record ClassedItem(
    String key, String kind, long at, String task, String source, String subject, String ref) {

  public ClassedItem {
    ref = ref == null ? "" : ref;
  }
}
