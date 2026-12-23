package dev.jagt.orchestrator.task.ticket;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * What a ticket may not hold for a machine to take it: {@code refusePatterns} are searched, case
 * aside, in its text, and a non-empty {@code allowedAttachmentTypes} lets in only the attachment
 * types it lists. Both empty screens nothing. A pattern that does not compile refuses every ticket:
 * a screen that cannot judge waves none through.
 */
public record TicketScreen(List<String> refusePatterns, List<String> allowedAttachmentTypes) {

  public TicketScreen {
    refusePatterns = cleaned(refusePatterns);
    allowedAttachmentTypes = cleaned(allowedAttachmentTypes);
  }

  public static TicketScreen defaults() {
    return new TicketScreen(List.of(), List.of());
  }

  public boolean isEmpty() {
    return refusePatterns.isEmpty() && allowedAttachmentTypes.isEmpty();
  }

  /** Empty where the ticket passes; the first match otherwise, never the matched text. */
  public Optional<Refusal> refusal(@Nullable String text, List<String> attachmentTypes) {
    String searched = text == null ? "" : text;
    Optional<Refusal> byText =
        refusePatterns.stream()
            .map(pattern -> byText(pattern, searched))
            .flatMap(Optional::stream)
            .findFirst();
    return byText.isPresent() ? byText : byAttachment(attachmentTypes);
  }

  private static Optional<Refusal> byText(String pattern, String text) {
    try {
      boolean matches =
          Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
              .matcher(text)
              .find();
      return matches ? Optional.of(new Refusal(Kind.REFUSE_PATTERN, pattern)) : Optional.empty();
    } catch (PatternSyntaxException _) {
      return Optional.of(new Refusal(Kind.PATTERN_UNUSABLE, pattern));
    }
  }

  private Optional<Refusal> byAttachment(List<String> attachmentTypes) {
    if (allowedAttachmentTypes.isEmpty()) {
      return Optional.empty();
    }
    Set<String> allowed =
        allowedAttachmentTypes.stream()
            .map(TicketScreen::normalized)
            .collect(Collectors.toUnmodifiableSet());
    return attachmentTypes.stream()
        .map(TicketScreen::normalized)
        .filter(type -> !type.isEmpty() && !allowed.contains(type))
        .findFirst()
        .map(type -> new Refusal(Kind.ATTACHMENT_TYPE, type));
  }

  private static String normalized(String type) {
    String lower = type.strip().toLowerCase(Locale.ROOT);
    return lower.startsWith(".") ? lower.substring(1) : lower;
  }

  private static List<String> cleaned(List<String> values) {
    return values.stream().filter(v -> v != null && !v.isBlank()).map(String::strip).toList();
  }

  /** The kind, and the pattern or the attachment type that refused the ticket. */
  public record Refusal(Kind kind, String detail) {

    public String reason() {
      return switch (kind) {
        case REFUSE_PATTERN -> "the ticket's text matches the refuse pattern " + detail;
        case ATTACHMENT_TYPE ->
            "the ticket carries a " + detail + " attachment, which tracker.screen does not allow";
        case PATTERN_UNUSABLE -> "the refuse pattern " + detail + " does not compile";
      };
    }
  }

  public enum Kind {
    REFUSE_PATTERN,
    ATTACHMENT_TYPE,
    PATTERN_UNUSABLE;

    public String id() {
      return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
  }
}
