package dev.jagt.gradle.testsfor;

import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.yaml.snakeyaml.Yaml;

record ScanRows(List<Row> rows) {

  private static final int BLOCK_DEPTH = 3;

  static ScanRows of(List<String> fitnessYaml, String backend) {
    Object root = new Yaml().load(String.join("\n", fitnessYaml));
    List<Row> rows = new ArrayList<>();
    if (root instanceof Map<?, ?> top) {
      collect(top, backend, List.of(), rows);
    }
    return new ScanRows(List.copyOf(rows));
  }

  boolean scans(String path) {
    return !blocksCovering(path).isEmpty();
  }

  Set<String> blocksCovering(String path) {
    Path file = Path.of(path);
    Set<String> blocks = new LinkedHashSet<>();
    for (Row row : rows) {
      if (row.matcher().matches(file)) {
        blocks.add(row.block());
      }
    }
    return blocks;
  }

  private static void collect(Object node, String backend, List<String> keys, List<Row> rows) {
    if (!(node instanceof Map<?, ?> map)) {
      return;
    }
    if ("scan".equals(map.get("engine")) || "size".equals(map.get("governs"))) {
      if (map.get("glob") instanceof String globs && !keys.isEmpty()) {
        String block =
            String.join(
                ".", keys.subList(0, Math.min(BLOCK_DEPTH, Math.max(1, keys.size() - 1))));
        for (String glob : topLevelCommas(globs)) {
          String resolved = Path.of(backend).resolve(glob.strip()).normalize().toString();
          rows.add(
              new Row(FileSystems.getDefault().getPathMatcher("glob:" + resolved), block));
        }
      }
      return;
    }
    map.forEach(
        (key, child) -> {
          List<String> deeper = new ArrayList<>(keys);
          deeper.add(String.valueOf(key));
          collect(child, backend, deeper, rows);
        });
  }

  private static List<String> topLevelCommas(String globs) {
    List<String> parts = new ArrayList<>();
    int depth = 0;
    int start = 0;
    for (int i = 0; i < globs.length(); i++) {
      char c = globs.charAt(i);
      depth += c == '{' ? 1 : c == '}' ? -1 : 0;
      if (c == ',' && depth == 0) {
        parts.add(globs.substring(start, i));
        start = i + 1;
      }
    }
    parts.add(globs.substring(start));
    return parts;
  }

  record Row(PathMatcher matcher, String block) {}
}
