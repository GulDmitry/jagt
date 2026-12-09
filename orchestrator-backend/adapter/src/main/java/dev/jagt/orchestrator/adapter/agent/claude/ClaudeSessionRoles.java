package dev.jagt.orchestrator.adapter.agent.claude;

/** The roles that read and answer a running Claude session, held together for the runtime. */
record ClaudeSessionRoles(ClaudeScreen screen, ClaudeTranscript transcript, ClaudeWords words) {}
