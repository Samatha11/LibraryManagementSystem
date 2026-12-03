package com.library;

import com.library.db.DatabaseHelper;
import com.library.model.Book;
import com.library.model.IssueRecord;
import com.library.model.Student;
import com.library.service.Library;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main class: entry point of the Library Management System.
 * Initializes the SQLite database and starts a built-in Java HTTP server
 * that serves the HTML/CSS/JS frontend and handles REST API requests.
 */
public class Main {
    private static final int PORT = Integer.parseInt(
        System.getenv().getOrDefault("PORT", "8080")
);
    private static final Path WEB_ROOT = Paths.get("web").toAbsolutePath().normalize();
    private static final Library library = new Library();

    public static void main(String[] args) {
        try {
            // 1. Initialize SQLite database and create tables if needed
            DatabaseHelper.initializeDatabase();

            // 2. Create and configure the built-in Core Java HTTP server
            HttpServer server = HttpServer.create(
        new InetSocketAddress("0.0.0.0", PORT), 0
);

            // API endpoints connected to our Library service object
            server.createContext("/api/dashboard", Main::handleDashboard);
            server.createContext("/api/books", Main::handleBooks);
            server.createContext("/api/issue", Main::handleIssueBook);
            server.createContext("/api/return", Main::handleReturnBook);
            server.createContext("/api/issues", Main::handleGetIssues);
            server.createContext("/api/students", Main::handleStudents);

            // Static website files (index.html, style.css, app.js)
            server.createContext("/", Main::handleStaticFiles);

            server.setExecutor(null); // Uses default executor
            server.start();

            System.out.println("====================================================");
            System.out.println("  Library Management System is running!");
            System.out.println("  Open in browser: http://localhost:" + PORT);
            System.out.println("  Press Ctrl+C (or Stop in VS Code) to stop.");
            System.out.println("====================================================");

        } catch (IOException e) {
            System.err.println("Could not start server on port " + PORT + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== API ROUTE HANDLERS ====================

    private static void handleDashboard(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }
        try {
            Map<String, Integer> stats = library.getDashboardStats();
            String json = "{"
                    + "\"totalBooks\":" + stats.getOrDefault("totalBooks", 0) + ","
                    + "\"issuedBooks\":" + stats.getOrDefault("issuedBooks", 0) + ","
                    + "\"availableBooks\":" + stats.getOrDefault("availableBooks", 0) + ","
                    + "\"totalTitles\":" + stats.getOrDefault("totalTitles", 0) + ","
                    + "\"totalStudents\":" + stats.getOrDefault("totalStudents", 0)
                    + "}";
            sendJson(exchange, 200, json);
        } catch (SQLException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleBooks(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        try {
            if ("GET".equalsIgnoreCase(method)) {
                String query = getQueryParam(exchange.getRequestURI().getRawQuery(), "q");
                List<Book> books = library.getBooks(query);
                sendJson(exchange, 200, booksToJson(books));
            } else if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> data = parseJsonObject(readRequestBody(exchange));
                int copies = parseIntSafe(data.get("totalCopies"), "Number of copies");

                Book newBook = new Book(
                        data.get("bookId"),
                        data.get("title"),
                        data.get("author"),
                        data.get("category"),
                        copies,
                        copies
                );
                Book saved = library.addBook(newBook);
                sendJson(exchange, 201, "{\"message\":\"Book added successfully!\",\"book\":" + bookToJson(saved) + "}");
            } else {
                sendError(exchange, 405, "Method not allowed.");
            }
        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (SQLException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleIssueBook(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }
        try {
            Map<String, String> data = parseJsonObject(readRequestBody(exchange));
            IssueRecord record = library.issueBook(
                    data.get("studentName"),
                    data.get("bookId"),
                    data.get("studentId")
            );
            sendJson(exchange, 201, "{\"message\":\"Book issued successfully!\",\"issue\":" + issueToJson(record) + "}");
        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (SQLException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleReturnBook(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }
        try {
            Map<String, String> data = parseJsonObject(readRequestBody(exchange));
            String issueIdStr = data.get("issueId");
            Integer issueId = (issueIdStr != null && !issueIdStr.trim().isEmpty())
                    ? parseIntSafe(issueIdStr, "Issue ID")
                    : null;

            IssueRecord returned = library.returnBook(issueId, data.get("bookId"), data.get("studentName"));
            sendJson(exchange, 200, "{\"message\":\"Book returned successfully!\",\"issue\":" + issueToJson(returned) + "}");
        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (SQLException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleGetIssues(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }
        try {
            String status = getQueryParam(exchange.getRequestURI().getRawQuery(), "status");
            boolean onlyActive = "ISSUED".equalsIgnoreCase(status);
            List<IssueRecord> records = library.getIssueRecords(onlyActive);
            sendJson(exchange, 200, issuesToJson(records));
        } catch (SQLException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }

    private static void handleStudents(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        try {
            if ("GET".equalsIgnoreCase(method)) {
                List<Student> students = library.getStudents();
                sendJson(exchange, 200, studentsToJson(students));
            } else if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> data = parseJsonObject(readRequestBody(exchange));
                Student student = new Student(
                        data.get("studentId"),
                        data.get("name"),
                        data.get("department"),
                        data.get("contactNumber")
                );
                Student saved = library.addStudent(student);
                sendJson(exchange, 201, "{\"message\":\"Student added successfully!\",\"student\":" + studentToJson(saved) + "}");
            } else {
                sendError(exchange, 405, "Method not allowed.");
            }
        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (SQLException e) {
            sendError(exchange, 500, "Database error: " + e.getMessage());
        }
    }

    // ==================== STATIC FILE HANDLER ====================

    private static void handleStaticFiles(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }

        String requestPath = exchange.getRequestURI().getPath();
        if (requestPath == null || "/".equals(requestPath)) {
            requestPath = "/index.html";
        }

        // Normalize path and prevent directory traversal outside web/
        Path filePath = WEB_ROOT.resolve(requestPath.substring(1)).normalize();
        if (!filePath.startsWith(WEB_ROOT) || !Files.exists(filePath) || Files.isDirectory(filePath)) {
            byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }

        byte[] content = Files.readAllBytes(filePath);
        exchange.getResponseHeaders().set("Content-Type", getMimeType(filePath.toString()));
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(content);
        }
    }

    private static String getMimeType(String fileName) {
        if (fileName.endsWith(".html")) return "text/html; charset=UTF-8";
        if (fileName.endsWith(".css")) return "text/css; charset=UTF-8";
        if (fileName.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (fileName.endsWith(".svg")) return "image/svg+xml";
        if (fileName.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    // ==================== HTTP & JSON HELPER METHODS ====================

    private static String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        sendJson(exchange, statusCode, "{\"error\":\"" + escapeJson(message) + "\"}");
    }

    private static int parseIntSafe(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid whole number.");
        }
    }

    private static String getQueryParam(String rawQuery, String key) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && key.equals(parts[0])) {
                return URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    /**
     * Lightweight flat JSON object parser (no external JSON library required).
     * Handles string values (including colons, commas, and escaped quotes) and numbers.
     */
    private static Map<String, String> parseJsonObject(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null) {
            return map;
        }
        String s = json.trim();
        if (s.isEmpty() || !s.startsWith("{") || !s.endsWith("}")) {
            return map;
        }

        int i = 1;
        int len = s.length() - 1;
        while (i < len) {
            while (i < len && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) {
                i++;
            }
            if (i >= len || s.charAt(i) != '"') break;

            int[] next = new int[1];
            String key = readJsonString(s, i, next);
            i = next[0];

            while (i < len && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ':')) {
                i++;
            }
            if (i >= len) break;

            String value;
            if (s.charAt(i) == '"') {
                value = readJsonString(s, i, next);
                i = next[0];
            } else {
                int start = i;
                while (i < len && s.charAt(i) != ',') {
                    i++;
                }
                value = s.substring(start, i).trim();
                if ("null".equals(value)) {
                    value = "";
                }
            }
            map.put(key, value);
        }
        return map;
    }

    private static String readJsonString(String s, int startQuoteIdx, int[] nextIdx) {
        StringBuilder sb = new StringBuilder();
        int i = startQuoteIdx + 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char escaped = s.charAt(i + 1);
                if (escaped == 'n') sb.append('\n');
                else if (escaped == 'r') sb.append('\r');
                else if (escaped == 't') sb.append('\t');
                else sb.append(escaped);
                i += 2;
            } else if (c == '"') {
                nextIdx[0] = i + 1;
                return sb.toString();
            } else {
                sb.append(c);
                i++;
            }
        }
        nextIdx[0] = i;
        return sb.toString();
    }

    private static String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r")
                   .replace("\t", "\\t");
    }

    private static String bookToJson(Book b) {
        return "{"
                + "\"bookId\":\"" + escapeJson(b.getBookId()) + "\","
                + "\"title\":\"" + escapeJson(b.getTitle()) + "\","
                + "\"author\":\"" + escapeJson(b.getAuthor()) + "\","
                + "\"category\":\"" + escapeJson(b.getCategory()) + "\","
                + "\"totalCopies\":" + b.getTotalCopies() + ","
                + "\"availableCopies\":" + b.getAvailableCopies() + ","
                + "\"available\":" + b.isAvailable()
                + "}";
    }

    private static String booksToJson(List<Book> books) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < books.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(bookToJson(books.get(i)));
        }
        return sb.append("]").toString();
    }

    private static String studentToJson(Student s) {
        return "{"
                + "\"studentId\":\"" + escapeJson(s.getStudentId()) + "\","
                + "\"name\":\"" + escapeJson(s.getName()) + "\","
                + "\"department\":\"" + escapeJson(s.getDepartment()) + "\","
                + "\"contactNumber\":\"" + escapeJson(s.getContactNumber()) + "\""
                + "}";
    }

    private static String studentsToJson(List<Student> students) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < students.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(studentToJson(students.get(i)));
        }
        return sb.append("]").toString();
    }

    private static String issueToJson(IssueRecord r) {
        return "{"
                + "\"issueId\":" + r.getIssueId() + ","
                + "\"bookId\":\"" + escapeJson(r.getBookId()) + "\","
                + "\"bookTitle\":\"" + escapeJson(r.getBookTitle()) + "\","
                + "\"studentName\":\"" + escapeJson(r.getStudentName()) + "\","
                + "\"studentId\":\"" + escapeJson(r.getStudentId()) + "\","
                + "\"issueDate\":\"" + escapeJson(r.getIssueDate()) + "\","
                + "\"returnDate\":\"" + escapeJson(r.getReturnDate()) + "\","
                + "\"status\":\"" + escapeJson(r.getStatus()) + "\""
                + "}";
    }

    private static String issuesToJson(List<IssueRecord> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(issueToJson(list.get(i)));
        }
        return sb.append("]").toString();
    }
}
