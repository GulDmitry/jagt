package dev.jagt.orchestrator.adapter.process;

import java.io.IOException;
import java.io.StringWriter;

/** Text that keeps at most a bound's worth and ends the read that overflows it. */
final class BoundedText implements Appendable {

  private final StringWriter text = new StringWriter();
  private final int max;
  private volatile boolean cut;

  BoundedText(int max) {
    this.max = max;
  }

  boolean cut() {
    return cut;
  }

  @Override
  public Appendable append(CharSequence added) throws IOException {
    int room = max - text.getBuffer().length();
    if (added.length() > room) {
      text.append(added, 0, room);
      cut = true;
      throw new IOException("output past " + max + " characters");
    }
    text.append(added);
    return this;
  }

  @Override
  public Appendable append(CharSequence added, int start, int end) throws IOException {
    return append(added.subSequence(start, end));
  }

  @Override
  public Appendable append(char added) throws IOException {
    return append(String.valueOf(added));
  }

  @Override
  public String toString() {
    return text.toString();
  }
}
