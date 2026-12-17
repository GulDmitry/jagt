package dev.jagt.orchestrator.eval;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

public record EvalQuorum(int runs, int passes, @Nullable Path stats) {

  public EvalQuorum {
    if (passes < 1 || passes > runs) {
      throw new IllegalArgumentException(
          "eval.passes " + passes + " must be between 1 and eval.runs " + runs);
    }
  }

  public static EvalQuorum configured() {
    int runs = Integer.getInteger("eval.runs", 3);
    String stats = System.getProperty("eval.stats");
    return new EvalQuorum(
        runs,
        Integer.getInteger("eval.passes", runs / 2 + 1),
        stats == null ? null : Path.of(stats));
  }

  public void hold(String name, EvalSpend spend, RunBody run) {
    long started = System.nanoTime();
    OptionalDouble spentBefore = spend.costUsd();
    List<String> failures = new ArrayList<>();
    int made = 0;
    // a run with no answer ends the case: a retry would wait as long again
    int stalled = 0;
    while (stalled == 0 && made - failures.size() < passes && failures.size() <= runs - passes) {
      made++;
      try {
        attempt(name, run);
      } catch (EvalStalled stall) {
        // every failure of a run counts as one miss toward the quorum
        failures.add("run " + made + ": " + stall.getMessage());
        stalled++;
      } catch (AssertionError failure) {
        failures.add("run " + made + ": " + failure.getMessage());
      }
    }
    boolean held = made - failures.size() >= passes;
    LoggerFactory.getLogger(EvalQuorum.class)
        .atInfo()
        .setMessage(held ? "eval case held" : "eval case failed")
        .addKeyValue("case", name)
        .addKeyValue("passes", made - failures.size())
        .addKeyValue("runs", made)
        .log();
    EvalStats.record(
        stats,
        name,
        held,
        made,
        (System.nanoTime() - started) / 1e9,
        costSince(spentBefore, spend.costUsd()),
        stalled);
    if (!held) {
      throw new AssertionError(
          name
              + " passed "
              + (made - failures.size())
              + " of "
              + made
              + " runs, "
              + passes
              + " needed:\n"
              + String.join("\n", failures));
    }
  }

  private static void attempt(String name, RunBody run) {
    try {
      run.run();
    } catch (IOException failure) {
      throw new AssertionError("eval run of " + name + " failed: " + failure.getMessage(), failure);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("eval case interrupted: " + name, interrupted);
    }
  }

  private static OptionalDouble costSince(OptionalDouble before, OptionalDouble after) {
    if (before.isEmpty() || after.isEmpty()) {
      return OptionalDouble.empty();
    }
    return OptionalDouble.of(after.getAsDouble() - before.getAsDouble());
  }

  @FunctionalInterface
  public interface RunBody {

    void run() throws IOException, InterruptedException;
  }
}
