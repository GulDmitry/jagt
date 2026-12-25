package dev.jagt.orchestrator.port;

/**
 * How a job reports a failure it handled itself, and what it has to show. The job counts as failed
 * with that cause until its next run begins; a run that books nothing ends clean. A job holds no
 * catch of its own: a failure of the whole run is thrown to the runner, one item's is isolated
 * here.
 */
public interface JobFaults {

  /** Booked against the job running on this thread; on a thread no job runs on, nothing is. */
  void faulted(String cause);

  /**
   * Runs {@code work} as one item of this run: a {@link PortFailure} it throws is logged with
   * {@code subject} and {@code effect}, booked against the job running on this thread, and the
   * caller goes on with the next item.
   */
  void isolated(String subject, String effect, Runnable work);

  /**
   * What the job running on this thread shows of this run, in its row; kept until a later run
   * reports another.
   */
  void reported(String summary);

  /** {@code work} for another thread, booked against the job running on this one. */
  Runnable carry(Runnable work);
}
