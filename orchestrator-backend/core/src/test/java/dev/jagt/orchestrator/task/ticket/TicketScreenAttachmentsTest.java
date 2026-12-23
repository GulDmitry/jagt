package dev.jagt.orchestrator.task.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.ticket.TicketScreen.Kind;
import dev.jagt.orchestrator.task.ticket.TicketScreen.Refusal;
import java.util.List;
import org.junit.jupiter.api.Test;

class TicketScreenAttachmentsTest {

  @Test
  void refusesAnAttachmentTypeTheAllowListLacks() {
    TicketScreen screen = new TicketScreen(List.of(), List.of("png", "pdf"));

    assertThat(screen.refusal("The widget layout is off", List.of("png", "xlsx")))
        .contains(new Refusal(Kind.ATTACHMENT_TYPE, "xlsx"));
  }

  @Test
  void readsAnAttachmentTypeAndAnAllowedOneAlikeWhateverTheirCaseOrDot() {
    TicketScreen screen = new TicketScreen(List.of(), List.of(".PNG", " pdf "));

    assertThat(screen.refusal("The widget layout is off", List.of("png", ".Pdf"))).isEmpty();
  }

  @Test
  void allowsEveryAttachmentWhileTheAllowListIsEmpty() {
    TicketScreen screen = new TicketScreen(List.of("iban"), List.of());

    assertThat(screen.refusal("The widget layout is off", List.of("exe", "zip"))).isEmpty();
  }

  @Test
  void passesTicketWithNoAttachmentUnderAllowList() {
    TicketScreen screen = new TicketScreen(List.of(), List.of("png"));

    assertThat(screen.refusal("The widget layout is off", List.of())).isEmpty();
  }
}
