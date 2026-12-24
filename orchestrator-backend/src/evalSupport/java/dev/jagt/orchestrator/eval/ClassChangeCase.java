package dev.jagt.orchestrator.eval;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A recurring class of mistakes recorded as {@code items}, and the change expected for its {@code
 * home}: a file whose path matches {@code path} and whose text matches {@code pattern}.
 */
public record ClassChangeCase(
    String name,
    String home,
    List<String> paths,
    List<String> items,
    Pattern path,
    Pattern pattern) {

  public static List<ClassChangeCase> all() {
    return RoleCases.of("refine", ClassChangeCase::parse);
  }

  private static ClassChangeCase parse(String yaml) {
    Map<String, Object> root = Yamls.load(yaml);
    Map<String, Object> expect = Yamls.map(root.get("expect"));
    return new ClassChangeCase(
        Yamls.text(root.get("case")),
        Yamls.text(root.get("home")),
        Yamls.texts(root.get("paths")),
        Yamls.texts(root.get("items")),
        Pattern.compile(Yamls.text(expect.get("path"))),
        Pattern.compile(Yamls.text(expect.get("pattern")), Pattern.CASE_INSENSITIVE));
  }
}
