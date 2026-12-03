package com.library.db;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

/**
 * DatabaseHelper manages SQLite JDBC connections and initializes database tables.
 * Keeping database logic in one helper class makes the code modular and easy to maintain.
 */
public class DatabaseHelper {
    // SQLite database file stored inside the project's "database" folder
   private static final String DB_FOLDER =
        System.getenv().getOrDefault("DB_DIR", "database");

private static final String DB_URL =
        "jdbc:sqlite:" + DB_FOLDER + File.separator + "library.db";

    /**
     * Opens and returns a new JDBC Connection to the SQLite database.
     */
    public static Connection getConnection() throws SQLException {
        try {
            // Explicitly load the SQLite JDBC driver class
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite JDBC driver JAR not found in classpath.", e);
        }
        return DriverManager.getConnection(DB_URL);
    }

    /**
     * Creates required tables if they do not already exist and seeds starter sample data
     * when the database is created for the first time.
     */
    public static void initializeDatabase() {
        File folder = new File(DB_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }

        String createBooksTable = """
                CREATE TABLE IF NOT EXISTS books (
                    book_id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    author TEXT NOT NULL,
                    category TEXT NOT NULL,
                    total_copies INTEGER NOT NULL CHECK (total_copies >= 0),
                    available_copies INTEGER NOT NULL CHECK (available_copies >= 0)
                );
                """;

        String createStudentsTable = """
                CREATE TABLE IF NOT EXISTS students (
                    student_id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    department TEXT NOT NULL,
                    contact_number TEXT NOT NULL
                );
                """;

        String createIssuedBooksTable = """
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
                """;

        // try-with-resources automatically closes Connection and Statement
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            // Enable foreign key constraints in SQLite
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute(createBooksTable);
            stmt.execute(createStudentsTable);
            stmt.execute(createIssuedBooksTable);

            seedInitialDataIfEmpty(conn);
            System.out.println("Database initialized successfully at " + DB_URL);

        } catch (SQLException e) {
            System.err.println("Failed to initialize database: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Inserts sample books, students, and two active issues only when the books table is empty.
     * This ensures the dashboard has realistic data ready for demonstration.
     */
    private static void seedInitialDataIfEmpty(Connection conn) throws SQLException {
        String countQuery = "SELECT COUNT(*) FROM books";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(countQuery)) {
            if (rs.next() && rs.getInt(1) > 0) {
                return; // Data already exists; do not overwrite user data
            }
        }

        String insertBookSql = "INSERT INTO books (book_id, title, author, category, total_copies, available_copies) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertBookSql)) {
            addSampleBook(ps, "B101", "Effective Java", "Joshua Bloch", "Programming", 5, 4);
            addSampleBook(ps, "B102", "Clean Code", "Robert C. Martin", "Software Engineering", 4, 4);
            addSampleBook(ps, "B103", "Introduction to Algorithms", "Thomas H. Cormen", "Computer Science", 3, 2);
            addSampleBook(ps, "B104", "Database System Concepts", "Abraham Silberschatz", "Databases", 6, 6);
            addSampleBook(ps, "B105", "Head First Java", "Kathy Sierra", "Programming", 5, 5);
        }

        String insertStudentSql = "INSERT OR IGNORE INTO students (student_id, name, department, contact_number) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertStudentSql)) {
            addSampleStudent(ps, "CS202501", "Aarav Sharma", "Computer Science", "9876543210");
            addSampleStudent(ps, "EC202502", "Priya Nair", "Electronics", "9876501234");
            addSampleStudent(ps, "IS202503", "Rohan Verma", "Information Science", "9123456780");
        }

        String insertIssueSql = "INSERT INTO issued_books (book_id, student_name, student_id, issue_date, status) VALUES (?, ?, ?, ?, 'ISSUED')";
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = conn.prepareStatement(insertIssueSql)) {
            ps.setString(1, "B101");
            ps.setString(2, "Aarav Sharma");
            ps.setString(3, "CS202501");
            ps.setString(4, today);
            ps.executeUpdate();

            ps.setString(1, "B103");
            ps.setString(2, "Priya Nair");
            ps.setString(3, "EC202502");
            ps.setString(4, today);
            ps.executeUpdate();
        }
    }

    private static void addSampleBook(PreparedStatement ps, String id, String title, String author,
                                      String category, int total, int available) throws SQLException {
        ps.setString(1, id);
        ps.setString(2, title);
        ps.setString(3, author);
        ps.setString(4, category);
        ps.setInt(5, total);
        ps.setInt(6, available);
        ps.executeUpdate();
    }

    private static void addSampleStudent(PreparedStatement ps, String id, String name,
                                         String dept, String contact) throws SQLException {
        ps.setString(1, id);
        ps.setString(2, name);
        ps.setString(3, dept);
        ps.setString(4, contact);
        ps.executeUpdate();
    }
}
