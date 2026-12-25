package dev.jagt.orchestrator.guard.check;

/** One check of a session's tool call, judged from the text on stdin. */
@FunctionalInterface
public interface CommandCheck {

  Verdict judge(String input);

  /** A guard's answer: the call passes, or it is refused with the reason the session reads. */
  sealed interface Verdict {

    static Verdict pass() {
      return new Pass();
    }

    static Verdict refuse(String reason) {
      return new Refused(reason);
    }

    record Pass() implements Verdict {}

    record Refused(String reason) implements Verdict {}
  }
}
