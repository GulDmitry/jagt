package dev.jagt.orchestrator.protocol.gateway;

public sealed interface Receipt {

  private static void requireSequence(long sequence) {
    if (sequence < 0) {
      throw new IllegalArgumentException("a sequence is 0 or more");
    }
  }

  record Accepted(long sequence) implements Receipt {

    public Accepted {
      requireSequence(sequence);
    }
  }

  record Refused(CaseId caseId) implements Receipt {}

  record Duplicate(long sequence) implements Receipt {

    public Duplicate {
      requireSequence(sequence);
    }
  }

  record Stale() implements Receipt {}
}
