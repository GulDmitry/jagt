## Why

`take.yml` assigns a `/take` commenter and says nothing else, so the issue shows an assignee and no comment naming the holder.
No spec states the take flow that decision 0286 holds. The engineering page is at its 200-line limit, so its three board security requirements move to the board's own security page.

## What Changes

- After assigning, `take.yml` comments on the issue that the commenter holds it and that `/drop` releases it.
- `engineering` gains the requirement "An outside contributor works only on an issue they hold", linking decision 0286.
- `engineering` loses "Identity is a password hash or an issuer", "Headers, cookies and transport are set for a hostile network" and
  "Management is exposed as little as possible"; `board-security` gains them unchanged.

## Capabilities

### Modified Capabilities

- `engineering`: the take flow added; three security requirements removed.
- `board-security`: the three security requirements added.
