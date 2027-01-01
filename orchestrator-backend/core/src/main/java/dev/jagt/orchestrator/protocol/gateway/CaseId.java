package dev.jagt.orchestrator.protocol.gateway;

import java.util.regex.Pattern;

public record CaseId(String value) {

  private static final Pattern KEBAB = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

  public CaseId {
    if (!KEBAB.matcher(value).matches()) {
      throw new IllegalArgumentException("a case id is kebab-case");
    }
  }
}
