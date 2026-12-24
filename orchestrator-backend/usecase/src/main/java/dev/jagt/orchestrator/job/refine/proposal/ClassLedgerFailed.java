package dev.jagt.orchestrator.job.refine.proposal;

import java.nio.file.Path;

/** The ledger of classes could not be written or read. */
public class ClassLedgerFailed extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public ClassLedgerFailed(Path folder, Throwable cause) {
    super("cannot use " + folder, cause);
  }
}
