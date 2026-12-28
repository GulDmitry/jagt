package dev.jagt.orchestrator.eval;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class DocsCases {

  private DocsCases() {}

  public static List<DocsCase> all() {
    return RoleCases.in(DocsCases::parse, RoleCases.prefixes(), Path.of("..", "docs", "eval"));
  }

  public static DocsCase parse(String yaml) {
    Map<String, Object> root = Yamls.load(yaml);
    return new DocsCase(
        Yamls.text(root.get("case")),
        Yamls.text(root.get("row")),
        Yamls.text(root.get("task")),
        new LinkedHashSet<>(Yamls.texts(root.get("opens"))));
  }
}
