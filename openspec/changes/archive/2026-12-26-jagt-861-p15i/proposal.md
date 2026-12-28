## Why

`McpHealth.servers`, `ReleaseFeed.latest`, `AgentPresence.agentLive`, `DiagramCheck.firstError` and `GitDistrust.distrusted` answered an `Optional`, a boolean or a thrown failure, so a failed read could look like nothing there (decision 0368, row `port-reads-typed`).

## What Changes

- The five reads answer a `Reading`: read, unreadable where the read failed, gone where nothing is there.
- A release feed answering a server error is `Unreadable`, no longer "no newer release": the reach mark names the feed.
- A CLI that cannot list its MCP servers is `Unreadable`: a read allows no MCP tool, and one WARN says so.
- Each other caller keeps its behaviour: an unread window or git state refuses a press, an unread picture check accepts the hand-back.
- A press refused for an unreadable git state names the read's cause, its detail is logged.
- `port-reads-typed` falls from 20 to 15.
