package dev.jagt.orchestrator.service.project.setting;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SettingRegions {

  private static final Pattern KEY_LINE =
      Pattern.compile("^( *)([A-Za-z0-9_.-]+):(?:([ \\t]+)(.*))?$");

  private final List<String> lines;

  SettingRegions(List<String> lines) {
    this.lines = lines;
  }

  Region root() {
    return new Region(0, trimmed(0, lines.size()), -1);
  }

  Region region(int at) {
    return new Region(
        at + 1, trimmed(at + 1, end(at)), FlowMappingText.indent(lines.get(at)).length());
  }

  int find(Region region, String key) {
    String child = null;
    for (int i = region.from(); i < region.to(); i++) {
      Matcher line = KEY_LINE.matcher(lines.get(i));
      if (!line.matches()) {
        continue;
      }
      child = child == null ? line.group(1) : child;
      if (line.group(1).equals(child) && line.group(2).equals(key)) {
        return i;
      }
    }
    return -1;
  }

  String childIndent(Region region) {
    for (int i = region.from(); i < region.to(); i++) {
      if (!FlowMappingText.isNote(lines.get(i))) {
        return FlowMappingText.indent(lines.get(i));
      }
    }
    return region.parent() < 0 ? "" : " ".repeat(region.parent()) + FlowMappingText.STEP;
  }

  Parts parts(int at) {
    Matcher line = KEY_LINE.matcher(lines.get(at));
    if (!line.matches()) {
      throw new IllegalArgumentException("Not a key line: " + lines.get(at).strip());
    }
    String rest = line.group(4) == null ? "" : line.group(4);
    int comment = FlowMappingText.commentAt(rest);
    return new Parts(
        line.group(1),
        line.group(2),
        line.group(3) == null ? "" : line.group(3),
        rest.substring(0, comment).stripTrailing(),
        rest.substring(comment));
  }

  int end(int at) {
    int indent = FlowMappingText.indent(lines.get(at)).length();
    for (int i = at + 1; i < lines.size(); i++) {
      String line = lines.get(i);
      int own = FlowMappingText.indent(line).length();
      if (!FlowMappingText.isNote(line)
          && (own < indent || (own == indent && !line.strip().startsWith("- ")))) {
        return i;
      }
    }
    return lines.size();
  }

  int trimmed(int from, int to) {
    int end = to;
    while (end > from && FlowMappingText.isNote(lines.get(end - 1))) {
      end--;
    }
    return end;
  }

  record Region(int from, int to, int parent) {}

  record Parts(String indent, String key, String gap, String value, String comment) {}
}
