package dev.jagt.orchestrator.stand.realwork;

import java.util.Optional;

/** A gap holds, as its requirement, what no requirement says yet. */
public record Owed(String capability, String requirement) {

  private static final String GAP = "gap";
  private static final String CAPABILITY_END = ": ";
  private static final int PARTS = 2;

  static Optional<Owed> requirement(String spec) {
    String[] parts = spec.split(CAPABILITY_END, PARTS);
    return parts.length == PARTS && !parts[0].isEmpty()
        ? Optional.of(new Owed(parts[0], parts[1]))
        : Optional.empty();
  }

  static Owed gap(String missing) {
    return new Owed(GAP, missing);
  }

  public boolean gap() {
    return GAP.equals(capability);
  }
}
