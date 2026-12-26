package dev.jagt.orchestrator.port;

/**
 * How a job isolates one failing item of its run, and what it has to show. The job counts as failed
 * with the first isolated cause until its next run begins. A job holds no catch of its own: the
 * outcome it returns says what it handled, a failure of the whole run is thrown to the runner and
 * one item's is isolated here.
 */
public interface JobFaults {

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

  /**
   * {@code work} for another thread, as {@link #isolated}: a {@link PortFailure} it throws is
   * logged with {@code subject} and {@code effect} and booked against the job running on this one.
   */
  Runnable carry(String subject, String effect, Runnable work);
}
