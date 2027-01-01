package dev.jagt.orchestrator.protocol.gateway;

public record MessageId(String value) {

  private static final int MAX = 64;

  public MessageId {
    if (value.isBlank()
        || value.length() > MAX
        || value.chars().anyMatch(Character::isWhitespace)) {
      throw new IllegalArgumentException(
          "a message id is 1 to " + MAX + " characters without whitespace");
    }
  }
}
