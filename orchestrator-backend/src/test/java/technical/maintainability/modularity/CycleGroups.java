package technical.maintainability.modularity;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.jgrapht.alg.connectivity.KosarajuStrongConnectivityInspector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;

final class CycleGroups {

  private CycleGroups() {}

  static List<String> of(Map<String, Set<String>> edges) {
    DefaultDirectedGraph<String, DefaultEdge> graph = new DefaultDirectedGraph<>(DefaultEdge.class);
    edges.keySet().forEach(graph::addVertex);
    edges.forEach((from, targets) ->
        targets.stream()
            .filter(graph::containsVertex)
            .forEach(target -> graph.addEdge(from, target)));
    return new KosarajuStrongConnectivityInspector<>(graph)
        .stronglyConnectedSets().stream()
            .filter(group -> group.size() > 1)
            .map(group -> "cycle: " + String.join(" <-> ", new TreeSet<>(group)))
            .sorted()
            .toList();
  }
}
