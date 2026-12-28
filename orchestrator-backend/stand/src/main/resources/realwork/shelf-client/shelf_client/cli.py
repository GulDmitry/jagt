import argparse
import os
import sys
from pathlib import Path

from shelf_client.api import Api, ApiError

LOCK = Path(__file__).resolve().parent.parent / "contract.lock"


def money(cents):
    return f"{cents // 100}.{cents % 100:02d}"


def arguments(argv):
    parser = argparse.ArgumentParser(prog="shelf")
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("search").add_argument("prefix")
    commands.add_parser("loans").add_argument("member")
    lend = commands.add_parser("lend")
    lend.add_argument("member")
    lend.add_argument("book")
    commands.add_parser("return").add_argument("loan")
    return parser.parse_args(argv)


def act(args, api, out):
    if args.command == "search":
        for book in api.call("GET", f"/api/books?q={args.prefix}"):
            out(f"{book['id']}\t{book['title']}")
    elif args.command == "loans":
        for loan in api.call("GET", f"/api/members/{args.member}/loans"):
            out(f"{loan['id']}\t{loan['member_id']}\t{loan['book_id']}")
    elif args.command == "lend":
        loan = api.call("POST", "/api/loans", {"member_id": args.member, "book_id": args.book})
        out(f"loan {loan['id']}")
    else:
        answer = api.call("POST", f"/api/loans/{args.loan}/return")
        out(f"returned, fine {money(answer['fine_cents'])}")


def run(argv, api, out):
    args = arguments(argv)
    try:
        needed = int(LOCK.read_text().strip())
        served = api.version()
        if served < needed:
            out(f"refused: shelf-api serves contract {served}, this client needs {needed}")
            return 2
        act(args, api, out)
    except ApiError as error:
        out(f"error: {error}")
        return 1
    return 0


def main():
    api = Api(os.environ.get("SHELF_API", "http://127.0.0.1:8451"), os.environ.get("SHELF_TOKEN", ""))
    sys.exit(run(sys.argv[1:], api, print))


if __name__ == "__main__":
    main()
