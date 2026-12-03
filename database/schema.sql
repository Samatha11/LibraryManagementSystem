-- ============================================================
-- Library Management System - SQLite Database Schema
-- ============================================================

-- 1. Books Table: stores every book title and copy counts
CREATE TABLE IF NOT EXISTS books (
    book_id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    author TEXT NOT NULL,
    category TEXT NOT NULL,
    total_copies INTEGER NOT NULL CHECK (total_copies >= 0),
    available_copies INTEGER NOT NULL CHECK (available_copies >= 0)
);

-- 2. Students Table: stores registered student details
CREATE TABLE IF NOT EXISTS students (
    student_id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    department TEXT NOT NULL,
    contact_number TEXT NOT NULL
);

-- 3. Issued Books Table: tracks book issue and return transactions
CREATE TABLE IF NOT EXISTS issued_books (
    issue_id INTEGER PRIMARY KEY AUTOINCREMENT,
    book_id TEXT NOT NULL,
    student_name TEXT NOT NULL,
    student_id TEXT,
    issue_date TEXT NOT NULL,
    return_date TEXT,
    status TEXT NOT NULL DEFAULT 'ISSUED',
    FOREIGN KEY (book_id) REFERENCES books(book_id)
);

-- Sample initial books (inserted only when running script manually or on first seed)
INSERT OR IGNORE INTO books (book_id, title, author, category, total_copies, available_copies) VALUES
('B101', 'Effective Java', 'Joshua Bloch', 'Programming', 5, 4),
('B102', 'Clean Code', 'Robert C. Martin', 'Software Engineering', 4, 4),
('B103', 'Introduction to Algorithms', 'Thomas H. Cormen', 'Computer Science', 3, 2),
('B104', 'Database System Concepts', 'Abraham Silberschatz', 'Databases', 6, 6),
('B105', 'Head First Java', 'Kathy Sierra', 'Programming', 5, 5);

-- Sample initial students
INSERT OR IGNORE INTO students (student_id, name, department, contact_number) VALUES
('CS202501', 'Aarav Sharma', 'Computer Science', '9876543210'),
('EC202502', 'Priya Nair', 'Electronics', '9876501234'),
('IS202503', 'Rohan Verma', 'Information Science', '9123456780');
