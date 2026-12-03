package com.library.service;

import com.library.db.DatabaseHelper;
import com.library.model.Book;
import com.library.model.IssueRecord;
import com.library.model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Library class contains the core business logic of the Library Management System.
 * All database operations (Add Book, View/Search Books, Issue, Return, Students)
 * are handled here with proper exception handling and SQL transactions.
 */
public class Library {

    /**
     * Adds a new book to the database.
     * Validates input fields and prevents duplicate Book IDs.
     */
    public Book addBook(Book book) throws SQLException {
        if (book == null) {
            throw new IllegalArgumentException("Book details cannot be empty.");
        }
        String bookId = requireText(book.getBookId(), "Book ID").toUpperCase();
        String title = requireText(book.getTitle(), "Book Name");
        String author = requireText(book.getAuthor(), "Author Name");
        String category = requireText(book.getCategory(), "Category");
        int copies = book.getTotalCopies();

        if (copies <= 0) {
            throw new IllegalArgumentException("Number of copies must be greater than 0.");
        }

        String checkSql = "SELECT 1 FROM books WHERE book_id = ?";
        String insertSql = "INSERT INTO books (book_id, title, author, category, total_copies, available_copies) VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseHelper.getConnection()) {
            try (PreparedStatement checkPs = conn.prepareStatement(checkSql)) {
                checkPs.setString(1, bookId);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalArgumentException("A book with ID '" + bookId + "' already exists.");
                    }
                }
            }

            try (PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
                insertPs.setString(1, bookId);
                insertPs.setString(2, title);
                insertPs.setString(3, author);
                insertPs.setString(4, category);
                insertPs.setInt(5, copies);
                insertPs.setInt(6, copies); // Initially, all copies are available
                insertPs.executeUpdate();
            }
        }

        return new Book(bookId, title, author, category, copies, copies);
    }

    /**
     * Fetches all books, or searches by title or author when a search query is provided.
     */
    public List<Book> getBooks(String searchQuery) throws SQLException {
        List<Book> books = new ArrayList<>();
        boolean hasQuery = searchQuery != null && !searchQuery.trim().isEmpty();

        String sql = hasQuery
                ? "SELECT book_id, title, author, category, total_copies, available_copies "
                  + "FROM books WHERE LOWER(title) LIKE ? OR LOWER(author) LIKE ? OR LOWER(book_id) LIKE ? "
                  + "ORDER BY book_id ASC"
                : "SELECT book_id, title, author, category, total_copies, available_copies "
                  + "FROM books ORDER BY book_id ASC";

        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasQuery) {
                String pattern = "%" + searchQuery.trim().toLowerCase() + "%";
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    books.add(new Book(
                            rs.getString("book_id"),
                            rs.getString("title"),
                            rs.getString("author"),
                            rs.getString("category"),
                            rs.getInt("total_copies"),
                            rs.getInt("available_copies")
                    ));
                }
            }
        }
        return books;
    }

    /**
     * Issues one copy of a book to a student.
     * Uses a database transaction so the issue record and available copy count stay in sync.
     */
    public IssueRecord issueBook(String studentName, String bookId, String studentId) throws SQLException {
        String cleanStudentName = requireText(studentName, "Student Name");
        String cleanBookId = requireText(bookId, "Book ID").toUpperCase();
        String cleanStudentId = studentId == null ? "" : studentId.trim().toUpperCase();

        String findBookSql = "SELECT title, available_copies FROM books WHERE book_id = ?";
        String decrementSql = "UPDATE books SET available_copies = available_copies - 1 WHERE book_id = ? AND available_copies > 0";
        String insertIssueSql = "INSERT INTO issued_books (book_id, student_name, student_id, issue_date, status) VALUES (?, ?, ?, ?, 'ISSUED')";

        try (Connection conn = DatabaseHelper.getConnection()) {
            conn.setAutoCommit(false); // Start transaction
            try {
                String bookTitle;
                int available;

                try (PreparedStatement ps = conn.prepareStatement(findBookSql)) {
                    ps.setString(1, cleanBookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Book ID '" + cleanBookId + "' was not found.");
                        }
                        bookTitle = rs.getString("title");
                        available = rs.getInt("available_copies");
                    }
                }

                if (available <= 0) {
                    throw new IllegalArgumentException("No copies of '" + bookTitle + "' are currently available.");
                }

                try (PreparedStatement ps = conn.prepareStatement(decrementSql)) {
                    ps.setString(1, cleanBookId);
                    int updated = ps.executeUpdate();
                    if (updated == 0) {
                        throw new IllegalArgumentException("Book copy could not be reserved. Please try again.");
                    }
                }

                String today = LocalDate.now().toString();
                int generatedId = 0;

                try (PreparedStatement ps = conn.prepareStatement(insertIssueSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, cleanBookId);
                    ps.setString(2, cleanStudentName);
                    ps.setString(3, cleanStudentId);
                    ps.setString(4, today);
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            generatedId = keys.getInt(1);
                        }
                    }
                }

                conn.commit(); // Save both changes together
                return new IssueRecord(generatedId, cleanBookId, bookTitle, cleanStudentName,
                        cleanStudentId, today, null, "ISSUED");

            } catch (SQLException | RuntimeException ex) {
                conn.rollback(); // Undo partial changes on any error
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    /**
     * Returns an issued book by Issue ID (or by Book ID when Issue ID is not provided)
     * and automatically increments the available copy count.
     */
    public IssueRecord returnBook(Integer issueId, String bookId, String studentName) throws SQLException {
        if ((issueId == null || issueId <= 0) && (bookId == null || bookId.trim().isEmpty())) {
            throw new IllegalArgumentException("Please provide an Issue ID or a Book ID to return.");
        }

        String selectIssueSql;
        if (issueId != null && issueId > 0) {
            selectIssueSql = """
                    SELECT i.issue_id, i.book_id, b.title, i.student_name, i.student_id, i.issue_date, i.status
                    FROM issued_books i
                    JOIN books b ON i.book_id = b.book_id
                    WHERE i.issue_id = ?
                    """;
        } else {
            boolean hasStudent = studentName != null && !studentName.trim().isEmpty();
            selectIssueSql = hasStudent
                    ? """
                      SELECT i.issue_id, i.book_id, b.title, i.student_name, i.student_id, i.issue_date, i.status
                      FROM issued_books i
                      JOIN books b ON i.book_id = b.book_id
                      WHERE i.book_id = ? AND LOWER(i.student_name) = ? AND i.status = 'ISSUED'
                      ORDER BY i.issue_id ASC LIMIT 1
                      """
                    : """
                      SELECT i.issue_id, i.book_id, b.title, i.student_name, i.student_id, i.issue_date, i.status
                      FROM issued_books i
                      JOIN books b ON i.book_id = b.book_id
                      WHERE i.book_id = ? AND i.status = 'ISSUED'
                      ORDER BY i.issue_id ASC LIMIT 1
                      """;
        }

        String markReturnedSql = "UPDATE issued_books SET status = 'RETURNED', return_date = ? WHERE issue_id = ?";
        String incrementBookSql = "UPDATE books SET available_copies = MIN(total_copies, available_copies + 1) WHERE book_id = ?";

        try (Connection conn = DatabaseHelper.getConnection()) {
            conn.setAutoCommit(false); // Start transaction
            try {
                int targetIssueId;
                String targetBookId;
                String bookTitle;
                String borrowerName;
                String borrowerId;
                String issueDate;
                String status;

                try (PreparedStatement ps = conn.prepareStatement(selectIssueSql)) {
                    if (issueId != null && issueId > 0) {
                        ps.setInt(1, issueId);
                    } else {
                        ps.setString(1, bookId.trim().toUpperCase());
                        if (studentName != null && !studentName.trim().isEmpty()) {
                            ps.setString(2, studentName.trim().toLowerCase());
                        }
                    }

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("No active issued record found for the given details.");
                        }
                        targetIssueId = rs.getInt("issue_id");
                        targetBookId = rs.getString("book_id");
                        bookTitle = rs.getString("title");
                        borrowerName = rs.getString("student_name");
                        borrowerId = rs.getString("student_id");
                        issueDate = rs.getString("issue_date");
                        status = rs.getString("status");
                    }
                }

                if ("RETURNED".equalsIgnoreCase(status)) {
                    throw new IllegalArgumentException("Issue #" + targetIssueId + " has already been returned.");
                }

                String today = LocalDate.now().toString();

                try (PreparedStatement ps = conn.prepareStatement(markReturnedSql)) {
                    ps.setString(1, today);
                    ps.setInt(2, targetIssueId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(incrementBookSql)) {
                    ps.setString(1, targetBookId);
                    ps.executeUpdate();
                }

                conn.commit();
                return new IssueRecord(targetIssueId, targetBookId, bookTitle, borrowerName,
                        borrowerId, issueDate, today, "RETURNED");

            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    /**
     * Lists issued book records (either only active ISSUED records or all records).
     */
    public List<IssueRecord> getIssueRecords(boolean onlyActive) throws SQLException {
        List<IssueRecord> records = new ArrayList<>();
        String sql = onlyActive
                ? """
                  SELECT i.issue_id, i.book_id, b.title, i.student_name, i.student_id, i.issue_date, i.return_date, i.status
                  FROM issued_books i
                  JOIN books b ON i.book_id = b.book_id
                  WHERE i.status = 'ISSUED'
                  ORDER BY i.issue_id DESC
                  """
                : """
                  SELECT i.issue_id, i.book_id, b.title, i.student_name, i.student_id, i.issue_date, i.return_date, i.status
                  FROM issued_books i
                  JOIN books b ON i.book_id = b.book_id
                  ORDER BY i.issue_id DESC
                  """;

        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                records.add(new IssueRecord(
                        rs.getInt("issue_id"),
                        rs.getString("book_id"),
                        rs.getString("title"),
                        rs.getString("student_name"),
                        rs.getString("student_id"),
                        rs.getString("issue_date"),
                        rs.getString("return_date"),
                        rs.getString("status")
                ));
            }
        }
        return records;
    }

    /**
     * Registers a new student in the database.
     */
    public Student addStudent(Student student) throws SQLException {
        if (student == null) {
            throw new IllegalArgumentException("Student details cannot be empty.");
        }
        String studentId = requireText(student.getStudentId(), "Student ID").toUpperCase();
        String name = requireText(student.getName(), "Student Name");
        String department = requireText(student.getDepartment(), "Department");
        String contact = requireText(student.getContactNumber(), "Contact Number");

        if (!contact.matches("[0-9+\\-\\s]{7,15}")) {
            throw new IllegalArgumentException("Please enter a valid contact number (7-15 digits).");
        }

        String checkSql = "SELECT 1 FROM students WHERE student_id = ?";
        String insertSql = "INSERT INTO students (student_id, name, department, contact_number) VALUES (?, ?, ?, ?)";

        try (Connection conn = DatabaseHelper.getConnection()) {
            try (PreparedStatement checkPs = conn.prepareStatement(checkSql)) {
                checkPs.setString(1, studentId);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalArgumentException("Student ID '" + studentId + "' is already registered.");
                    }
                }
            }

            try (PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
                insertPs.setString(1, studentId);
                insertPs.setString(2, name);
                insertPs.setString(3, department);
                insertPs.setString(4, contact);
                insertPs.executeUpdate();
            }
        }

        return new Student(studentId, name, department, contact);
    }

    /**
     * Fetches all registered students ordered by name.
     */
    public List<Student> getStudents() throws SQLException {
        List<Student> students = new ArrayList<>();
        String sql = "SELECT student_id, name, department, contact_number FROM students ORDER BY name ASC";

        try (Connection conn = DatabaseHelper.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                students.add(new Student(
                        rs.getString("student_id"),
                        rs.getString("name"),
                        rs.getString("department"),
                        rs.getString("contact_number")
                ));
            }
        }
        return students;
    }

    /**
     * Calculates summary counts for the Home Page Dashboard.
     */
    public Map<String, Integer> getDashboardStats() throws SQLException {
        Map<String, Integer> stats = new LinkedHashMap<>();
        String bookSql = "SELECT COUNT(*) AS titles, COALESCE(SUM(total_copies), 0) AS total_copies, COALESCE(SUM(available_copies), 0) AS available_copies FROM books";
        String issuedSql = "SELECT COUNT(*) AS active_issued FROM issued_books WHERE status = 'ISSUED'";
        String studentSql = "SELECT COUNT(*) AS total_students FROM students";

        try (Connection conn = DatabaseHelper.getConnection();
             Statement stmt = conn.createStatement()) {

            try (ResultSet rs = stmt.executeQuery(bookSql)) {
                if (rs.next()) {
                    stats.put("totalTitles", rs.getInt("titles"));
                    stats.put("totalBooks", rs.getInt("total_copies"));
                    stats.put("availableBooks", rs.getInt("available_copies"));
                }
            }

            try (ResultSet rs = stmt.executeQuery(issuedSql)) {
                if (rs.next()) {
                    stats.put("issuedBooks", rs.getInt("active_issued"));
                }
            }

            try (ResultSet rs = stmt.executeQuery(studentSql)) {
                if (rs.next()) {
                    stats.put("totalStudents", rs.getInt("total_students"));
                }
            }
        }
        return stats;
    }

    /**
     * Helper method to check that a required string field is not null or blank.
     */
    private String requireText(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }
}
