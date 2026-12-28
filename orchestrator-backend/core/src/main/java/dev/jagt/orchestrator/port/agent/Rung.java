package dev.jagt.orchestrator.port.agent;

import org.jspecify.annotations.Nullable;

/**
 * One step of the ladder a session climbs: the CLI, model and effort it runs; blank is that CLI's
 * own default.
 */
public record Rung(String cli, String model, String effort) {

  public Rung(@Nullable String cli, @Nullable String model, @Nullable String effort) {
    this.cli = cli == null ? "" : cli.strip();
    this.model = model == null ? "" : model.strip();
    this.effort = effort == null ? "" : effort.strip();
  }

  public static Rung none() {
    return new Rung("", "", "");
  }

  /** What a person reads of this rung; the CLI only where it is not {@code startCli}. */
  public String label(String startCli) {
    String at = effort.isEmpty() ? "" : " at " + effort;
    String named = (model.isEmpty() ? "the CLI's default" : model) + at;
    return cli.isEmpty() || cli.equals(startCli) ? named : cli + " " + named;
  }

  public Rung withModel(String named) {
    return new Rung(cli, named, effort);
  }
}
