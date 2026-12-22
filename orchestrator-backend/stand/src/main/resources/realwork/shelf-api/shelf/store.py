import sqlite3

SCHEMA = """
CREATE TABLE IF NOT EXISTS books (id TEXT PRIMARY KEY, title TEXT NOT NULL, isbn TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS members (id TEXT PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS loans (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    member_id TEXT NOT NULL,
    book_id TEXT NOT NULL,
    due_at INTEGER NOT NULL,
    renewed INTEGER NOT NULL DEFAULT 0,
    returned_on TEXT
);
CREATE TABLE IF NOT EXISTS audit (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    action TEXT NOT NULL,
    detail TEXT NOT NULL
);
"""

BOOKS = [
    ("b1", "Dune", "9780441172719"),
    ("b2", "Dubliners", "9780140186475"),
    ("b3", "Emma", "9780141439587"),
    ("b4", "Ulysses", "9780199535675"),
    ("b5", "Walden", "9780691096124"),
]
MEMBERS = [("m1", "Ada", "adult"), ("m2", "Bo", "student")]


def connect(path):
    db = sqlite3.connect(path)
    db.row_factory = sqlite3.Row
    db.executescript(SCHEMA)
    return db


def reset(path):
    db = connect(path)
    for table in ("loans", "audit", "books", "members"):
        db.execute(f"DELETE FROM {table}")
    db.executemany("INSERT INTO books VALUES (?, ?, ?)", BOOKS)
    db.executemany("INSERT INTO members VALUES (?, ?, ?)", MEMBERS)
    db.commit()
    return db


def record(db, action, detail):
    db.execute("INSERT INTO audit (action, detail) VALUES (?, ?)", (action, detail))
