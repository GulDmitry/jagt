from datetime import datetime, timedelta, timezone

from shelf.fines import fine_cents
from shelf.store import record

LOAN_LIMIT = 3
LOAN_DAYS = 14
PAGE_SIZE = 20

OPEN = "returned_on IS NULL"


class Refused(Exception):
    pass


def _noon_utc(day):
    return int(datetime(day.year, day.month, day.day, 12, tzinfo=timezone.utc).timestamp())


def _day(due_at):
    return datetime.fromtimestamp(due_at, timezone.utc).date()


def _loan(row):
    return {
        "id": row["id"],
        "member_id": row["member_id"],
        "book_id": row["book_id"],
        "due_at": row["due_at"],
        "renewed": bool(row["renewed"]),
    }


def _open_loan(db, loan_id):
    row = db.execute(f"SELECT * FROM loans WHERE id = ? AND {OPEN}", (loan_id,)).fetchone()
    if row is None:
        raise Refused("no such open loan")
    return row


def add_book(db, book_id, title, isbn):
    if db.execute("SELECT 1 FROM books WHERE id = ?", (book_id,)).fetchone():
        raise Refused("the book id is taken")
    db.execute("INSERT INTO books VALUES (?, ?, ?)", (book_id, title, isbn))
    db.commit()
    return {"id": book_id, "title": title, "isbn": isbn}


def search(db, query):
    rows = db.execute(
        "SELECT id, title, isbn FROM books WHERE substr(title, 1, length(?)) = ? ORDER BY title LIMIT ?",
        (query, query, PAGE_SIZE),
    )
    return [dict(row) for row in rows]


def lend(db, member_id, book_id, today):
    if db.execute("SELECT 1 FROM members WHERE id = ?", (member_id,)).fetchone() is None:
        raise Refused("no such member")
    if db.execute("SELECT 1 FROM books WHERE id = ?", (book_id,)).fetchone() is None:
        raise Refused("no such book")
    if db.execute(f"SELECT 1 FROM loans WHERE book_id = ? AND {OPEN}", (book_id,)).fetchone():
        raise Refused("the book is on loan")
    held = db.execute(f"SELECT count(*) FROM loans WHERE member_id = ? AND {OPEN}", (member_id,))
    if held.fetchone()[0] >= LOAN_LIMIT:
        raise Refused(f"the member holds {LOAN_LIMIT} loans")
    due_at = _noon_utc(today + timedelta(days=LOAN_DAYS))
    made = db.execute(
        "INSERT INTO loans (member_id, book_id, due_at) VALUES (?, ?, ?)",
        (member_id, book_id, due_at),
    )
    record(db, "lend", f"{member_id} {book_id}")
    db.commit()
    return _loan(_open_loan(db, made.lastrowid))


def renew(db, loan_id):
    row = _open_loan(db, loan_id)
    if row["renewed"]:
        raise Refused("the loan was renewed once")
    due_at = _noon_utc(_day(row["due_at"]) + timedelta(days=LOAN_DAYS))
    db.execute("UPDATE loans SET due_at = ?, renewed = 1 WHERE id = ?", (due_at, loan_id))
    record(db, "renew", str(loan_id))
    db.commit()
    return _loan(_open_loan(db, loan_id))


def give_back(db, loan_id, today):
    row = _open_loan(db, loan_id)
    fine = fine_cents((today - _day(row["due_at"])).days)
    db.execute("UPDATE loans SET returned_on = ? WHERE id = ?", (today.isoformat(), loan_id))
    record(db, "return", f"{loan_id} fine {fine}")
    db.commit()
    return {"loan": _loan(row), "fine_cents": fine}


def loans_of(db, member_id):
    rows = db.execute(f"SELECT * FROM loans WHERE member_id = ? AND {OPEN} ORDER BY id", (member_id,))
    return [_loan(row) for row in rows]


def notice(db, member_id, today):
    lines = []
    for loan in loans_of(db, member_id):
        days = (today - _day(loan["due_at"])).days
        if days > 0:
            lines.append(f"{loan['book_id']} is {days} days overdue, fine so far {fine_cents(days)} cents")
    return lines


def late_members(db, today):
    rows = db.execute(
        f"SELECT DISTINCT member_id FROM loans WHERE {OPEN} AND due_at < ? ORDER BY member_id",
        (_noon_utc(today),),
    )
    return [row["member_id"] for row in rows]
