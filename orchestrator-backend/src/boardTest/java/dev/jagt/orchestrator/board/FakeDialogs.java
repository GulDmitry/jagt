package dev.jagt.orchestrator.board;

import com.microsoft.playwright.Page;
import java.util.concurrent.atomic.AtomicReference;

final class FakeDialogs {

  private FakeDialogs() {}

  static AtomicReference<String> dismissed(Page page) {
    AtomicReference<String> asked = new AtomicReference<>();
    page.onDialog(dialog -> {
      asked.set(dialog.message());
      dialog.dismiss();
    });
    return asked;
  }
}
