package dev.jagt.statechart;

import java.util.Optional;
import java.util.function.Function;

record Workings<E, X, F>(
    Regions<E, F> regions,
    Edges<E, F> edges,
    Evaluation<E, X, F> evaluation,
    int ceiling,
    Optional<Function<Completed, E>> completion) {}
