package dev.jagt.orchestrator.startup.instance;

import lombok.RequiredArgsConstructor;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Holds each repository's lock from the start until the web server has stopped. */
@Component
@RequiredArgsConstructor
public class RepositoryLockHold implements SmartLifecycle {

  /** Stops after the web server's stop phase (default phase minus 2048). */
  static final int PHASE = DEFAULT_PHASE - 3072;

  private final RepositoryLocks locks;
  private boolean running;

  @EventListener(ContextRefreshedEvent.class)
  public void take() {
    locks.take();
  }

  @Override
  public void start() {
    running = true;
  }

  @Override
  public boolean isRunning() {
    return running;
  }

  @Override
  public int getPhase() {
    return PHASE;
  }

  @Override
  public void stop() {
    running = false;
    locks.release();
  }
}
