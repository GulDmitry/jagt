# shelf-client — what it does

A command line for the staff of the library, calling `shelf-api`. Each requirement has its number; a test names the
requirement it pins.

| no. | requirement |
|-----|-------------|
| C1 | `shelf loans <member>` lists the member's loans: loan, member, book. |
| C2 | `shelf lend <member> <book>` makes a loan and prints its number. |
| C3 | `shelf return <loan>` returns a loan and prints its fine in units and cents, `10.50` for 1050 cents. |
| C4 | `shelf search <prefix>` lists the books whose title starts with the prefix. |
| C5 | The client refuses to work against an API serving a contract below `contract.lock`. |
| C6 | The API's address is `SHELF_API`, its token `SHELF_TOKEN`; neither is written in a file. |
| C7 | A refusal of the API is printed as `error: <its words>` and the command exits 1. |

The paths and fields it reads are `shelf-api`'s `CONTRACT.md`, at the version in [`contract.lock`](contract.lock).
