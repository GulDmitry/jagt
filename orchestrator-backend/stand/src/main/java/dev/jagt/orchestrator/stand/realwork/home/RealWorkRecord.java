package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import java.util.List;
import java.util.stream.Collectors;

/** What a case owes beside what its run showed, for whoever judges the run. */
public record RealWorkRecord(RealWorkCase work, RunTrack track, List<String> observed) {

  public String text() {
    String human =
        work.expects().human().isEmpty() ? "" : "human: " + work.expects().human() + "\n";
    return """
    # %s on the %s track

    must: %s
    %send: %s

    ## Observed

    %s\
    """
        .formatted(
            work.id(),
            track.id(),
            work.expects().must(),
            human,
            work.expects().end(),
            observed.stream().map(line -> "- " + line + "\n").collect(Collectors.joining()));
  }
}
