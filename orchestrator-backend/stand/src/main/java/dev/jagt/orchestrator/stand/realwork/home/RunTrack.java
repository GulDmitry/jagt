package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.StandFailure;
import java.util.Arrays;
import java.util.Locale;

/** Which shipped starter jagt runs a case on. */
public enum RunTrack {
  SERVER("jagt.server.yml.dist"),
  DESKTOP("jagt.desktop.yml.dist");

  private final String starter;

  RunTrack(String starter) {
    this.starter = starter;
  }

  public static RunTrack named(String name) {
    return Arrays.stream(values())
        .filter(track -> track.id().equals(name))
        .findFirst()
        .orElseThrow(() -> new StandFailure("no real-work track is named " + name));
  }

  public String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  String starter() {
    return starter;
  }
}
