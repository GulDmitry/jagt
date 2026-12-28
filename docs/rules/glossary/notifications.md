# Notification terms

[← glossary](../glossary.md) · [AGENTS.md](../../../AGENTS.md)

Sources: Richardson, *Microservices Patterns* (2018), transactional outbox; Hohpe, Woolf, *Enterprise Integration Patterns* (2003).

| term | definition |
|------|------------|
| point | *jagt's own*: a fact that stands (`flow/role/Point`), told once per key to the channels a route names |
| channel | *jagt's own*: a way to tell a point, of kind `desktop`, `teams`, `command` or `model`, named under `notifications.channels` |
| route | *jagt's own*: one point told to one channel, with its title, text, `when` and `expires` |
| placeholder | *jagt's own*: a name declared once with its sphere and read; a route's text, a `when` entry and a model input fill from it ([0384](../../decisions/0384-a-channel-may-be-a-model-call-with-json-in-and-out.md)) |
| outbox | a record of each delivery, made due before its send and settled by its answer, so a restart loses none (`ToldOnce.points`) |
| delivery key | an idempotency key: task, point, key and channel as one string, the same on every attempt, so a receiver drops a repeat |
| at-least-once | a delivery is sent until its answer settles it: a restart may repeat one, never lose one |
