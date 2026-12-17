package dev.jagt.orchestrator.adapter.terminal;

import org.jspecify.annotations.Nullable;

/** Defaulting a configured session name. */
public final class SessionNames {

  private SessionNames() {}

  public static String resolve(@Nullable String configured) {
    return configured == null || configured.isBlank() ? "jagt" : configured;
  }
}
