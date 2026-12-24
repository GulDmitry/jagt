package dev.jagt.orchestrator.testing;

import java.io.InputStream;
import java.io.OutputStream;

public final class FakeHeldProcess extends Process {

  private volatile boolean alive = true;

  @Override
  public boolean isAlive() {
    return alive;
  }

  @Override
  public OutputStream getOutputStream() {
    return OutputStream.nullOutputStream();
  }

  @Override
  public InputStream getInputStream() {
    return InputStream.nullInputStream();
  }

  @Override
  public InputStream getErrorStream() {
    return InputStream.nullInputStream();
  }

  @Override
  public int waitFor() {
    return exitValue();
  }

  @Override
  public int exitValue() {
    if (alive) {
      throw new IllegalThreadStateException("still running");
    }
    return 143;
  }

  @Override
  public void destroy() {
    alive = false;
  }
}
