package dev.jagt.orchestrator.job.host;

/** The jar this process runs from was rewritten, so its next class load can fail. */
public class RunningJarRewritten extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public RunningJarRewritten(String jar) {
    super("running jar rewritten, class loading corrupt: " + jar);
  }
}
