package dev.jagt.orchestrator.port;

/**
 * How a job reports a failure it handled itself, and what it has to show. The job counts as failed
 * with that cause until its next run begins; a run that books nothing ends clean.
 */
public interface JobFaults {

  /** Booked against the job running on this thread; on a thread no job runs on, nothing is. */
  void faulted(String cause);

  /**
   * What the job running on this thread shows of this run, in its row; kept until a later run
   * reports another.
   */
  void reported(String summary);

  /** {@code work} for another thread, booked against the job running on this one. */
  Runnable carry(Runnable work);
}
