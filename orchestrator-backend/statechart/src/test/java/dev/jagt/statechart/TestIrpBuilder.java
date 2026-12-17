package dev.jagt.statechart;

import java.util.Set;

record TestIrpBuilder() {

  static final RegionId<Peer> PEER = new RegionId<>("peer", Peer.class);

  static final RegionId<Node> NODE = new RegionId<>("node", Node.class);

  static StatechartBuilder<Ev, String, String> skeleton() {
    return Statechart.<Ev, String, String>builder()
        .compounds()
        .compound(NODE, Node.S0, Node.S01, Node.S01, Node.S02)
        .compounds()
        .compound(NODE, Node.S1, Node.S11, Node.S11, Node.S12)
        .transitions()
        .onMatching(NODE, Node.S01, "next", e -> "next".equals(e.name()))
        .to(Node.S02)
        .transitions()
        .onMatching(NODE, Node.S11, "next", e -> "next".equals(e.name()))
        .to(Node.S12)
        .transitions()
        .onMatching(NODE, Node.S0, "bad", e -> "bad".equals(e.name()))
        .to(Node.FAIL)
        .transitions()
        .onMatching(NODE, Node.S0, "enter1", e -> "enter1".equals(e.name()))
        .to(Node.S1)
        .transitions()
        .onMatching(NODE, Node.S1, "end", e -> "end".equals(e.name()))
        .to(Node.PASS);
  }

  static Set<Node> finals() {
    return Set.of(Node.PASS, Node.FAIL);
  }

  enum Node {
    S0,
    S01,
    S02,
    S1,
    S11,
    S12,
    PASS,
    FAIL
  }

  enum Peer {
    PS1,
    S1
  }

  record Ev(String name) {}
}
