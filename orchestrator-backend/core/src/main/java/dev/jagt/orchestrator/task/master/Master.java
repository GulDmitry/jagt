package dev.jagt.orchestrator.task.master;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * What the Master left on a task: the step it offered the human instead of pressing, the digest of
 * the question it gave no usable answer to, the arrival at which it pressed deploy, the fingerprint
 * and round of the verdict jagt wrote for it, the key of the stop it was last asked about, and the
 * stops it lifted since the human's last lift or deploy, and the rights the human handed it on this
 * task alone. An empty string, a zero round and an empty list are none.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record Master(
    String left,
    String unanswered,
    String pressedDeploy,
    String seal,
    long sealedRound,
    String askedStop,
    Integer liftedStops,
    List<String> handed) {

  public Master {
    left = left == null ? "" : left;
    unanswered = unanswered == null ? "" : unanswered;
    pressedDeploy = pressedDeploy == null ? "" : pressedDeploy;
    seal = seal == null ? "" : seal;
    askedStop = askedStop == null ? "" : askedStop;
    liftedStops = liftedStops == null ? 0 : liftedStops;
    handed = handed == null ? List.of() : List.copyOf(handed);
  }

  public static Master defaults() {
    return new Master("", "", "", "", 0, "", 0, List.of());
  }

  public Master withLeft(String left) {
    return new Master(
        left, unanswered, pressedDeploy, seal, sealedRound, askedStop, liftedStops, handed);
  }

  public Master withUnanswered(String unanswered) {
    return new Master(
        left, unanswered, pressedDeploy, seal, sealedRound, askedStop, liftedStops, handed);
  }

  public Master withPressedDeploy(String arrival) {
    return new Master(left, unanswered, arrival, seal, sealedRound, askedStop, liftedStops, handed);
  }

  public Master withSeal(String seal, long round) {
    return new Master(left, unanswered, pressedDeploy, seal, round, askedStop, liftedStops, handed);
  }

  public Master withAskedStop(String askedStop) {
    return new Master(
        left, unanswered, pressedDeploy, seal, sealedRound, askedStop, liftedStops, handed);
  }

  public Master withLiftedStops(int liftedStops) {
    return new Master(
        left, unanswered, pressedDeploy, seal, sealedRound, askedStop, liftedStops, handed);
  }

  /** The right handed to the Master on this task, or taken back, the list staying sorted. */
  public Master withHanded(String right, boolean hand) {
    Set<String> rights = new TreeSet<>(handed);
    if (hand) {
      rights.add(right);
    } else {
      rights.remove(right);
    }
    return new Master(
        left,
        unanswered,
        pressedDeploy,
        seal,
        sealedRound,
        askedStop,
        liftedStops,
        List.copyOf(rights));
  }

  @JsonIgnore
  public boolean isEmpty() {
    return equals(defaults());
  }
}
