package dev.jagt.orchestrator.job.fault;

import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

/** The steps one seed names: any step kind in any order, so a run is replayed from its seed. */
final class FaultRunModel {

  static final int LENGTH = 12;

  private FaultRunModel() {}

  static List<FaultEventModel> steps(long seed) {
    SplittableRandom random = new SplittableRandom(seed);
    List<FaultEventModel> kinds = FaultEventModel.steps();
    return IntStream.range(0, LENGTH)
        .mapToObj(_ -> kinds.get(random.nextInt(kinds.size())))
        .toList();
  }
}
