package dev.jagt.gradle.testsfor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class RoleEvals {

  private static final Pattern TOP_KEY = Pattern.compile("^ {0,2}[A-Za-z]");
  private static final Pattern ROLE_HEADER =
      Pattern.compile("^ {2,6}(?:# )?([a-z][a-z-]*):\\s*(?:#.*)?$");
  private static final Pattern MODEL_KEY = Pattern.compile("^\\s*(?:#\\s*)?model:");

  private final Repo repo;
  private final Selection selection;

  RoleEvals(Repo repo, Selection selection) {
    this.repo = repo;
    this.selection = selection;
  }

  void take(String path) {
    String[] parts = path.split("/");
    if (path.startsWith("roles/") && parts.length > 2 && isEvalFile(path, parts[1])) {
      selection.roleEvals().add(parts[1]);
    }
    if (path.endsWith(".yml.dist") && !path.contains("/")) {
      namingModelKey(path);
    }
  }

  private boolean isEvalFile(String path, String role) {
    String eval = "roles/" + role + "/eval";
    return (path.endsWith(".dist") || path.startsWith(eval + "/")) && repo.exists(eval);
  }

  private void namingModelKey(String path) {
    String current = null;
    for (String line : repo.linesOf(path)) {
      if (TOP_KEY.matcher(line).find()) {
        current = null;
      }
      Matcher header = ROLE_HEADER.matcher(line);
      if (header.find() && repo.exists("roles/" + header.group(1) + "/eval")) {
        current = header.group(1);
      } else if (current != null && MODEL_KEY.matcher(line).find()) {
        selection.roleEvals().add(current);
      }
    }
  }
}
