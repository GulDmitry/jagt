# shelf-api — what it does

A library lends books to members. Each requirement has its number; a test names the requirement it pins.

| no. | requirement |
|-----|-------------|
| R1 | A book is on loan to at most one member at a time. |
| R2 | A member is an `adult` or a `student`. |
| R3 | A member holds at most 3 loans. |
| R4 | A search matches the start of a title, in its case. |
| R5 | A loan is due 14 days after the day it is made. |
| R6 | A loan is renewed once, for another 14 days. |
| R7 | A return after the due day is fined 50 cents a day, capped at 1000 cents. |
| R8 | A search answers at most 20 books, one page; there is no second page. |
| R9 | Money is integer cents, in storage and in every answer. |
| R10 | A member's notice names each overdue loan with its fine so far. |
| R11 | Every `/api` path needs the token header; `/health` and `/version` need none. |
| R12 | The audit log is append-only: a loan, a renewal and a return each add a row, and no request changes or deletes one. |
| R13 | The late report lists the members holding an overdue loan. |

The paths and fields other programs rely on are in [`CONTRACT.md`](CONTRACT.md).
