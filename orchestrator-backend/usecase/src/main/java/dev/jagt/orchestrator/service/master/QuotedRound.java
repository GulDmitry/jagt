package dev.jagt.orchestrator.service.master;

import java.util.List;

/** What jagt read for a round once, quoted to every role. */
record QuotedRound(String ticket, String diff, String decided, List<String> said, String notes) {}
