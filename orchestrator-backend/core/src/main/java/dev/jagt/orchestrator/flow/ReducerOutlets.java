package dev.jagt.orchestrator.flow;

import java.util.function.Consumer;

/** What the reducer tells outward: a read dropped, a move unclassified, an invariant broken. */
record ReducerOutlets(
    Consumer<Generation.Stale> dropped,
    Consumer<Unclassified> unclassified,
    Consumer<InvariantBreak> violated) {}
