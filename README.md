# Library Management System (3rd Semester Java Mini Project)

A beginner-friendly, full-stack **Library Management System Website** built with **Core Java** (`com.sun.net.httpserver.HttpServer`), **SQLite JDBC**, and a clean **HTML / CSS / JavaScript** frontend.

---

## Project Folder Structure

```text
LibraryManagementSystem/
├── .vscode/
│   ├── extensions.json       # Recommends VS Code Extension Pack for Java
│   ├── launch.json           # Press F5 / Run to launch com.library.Main
│   └── settings.json         # Points VS Code Java to src/, bin/, and lib/*.jar
├── database/
│   ├── schema.sql            # SQLite table definitions and sample records
│   └── library.db            # Auto-created SQLite database file on first run
├── lib/
│   ├── sqlite-jdbc-3.47.1.0.jar
│   ├── slf4j-api-2.0.16.jar
│   └── slf4j-nop-2.0.16.jar
├── src/
│   └── com/library/
│       ├── Main.java                 # Starts HTTP server & maps REST endpoints
│       ├── db/DatabaseHelper.java    # JDBC connection & table initialization
│       ├── model/
│       │   ├── Book.java             # Book POJO (encapsulation & constructors)
│       │   ├── Student.java          # Student POJO
│       │   └── IssueRecord.java      # Issued/returned transaction POJO
│       └── service/
│           └── Library.java          # Business logic, SQL queries & transactions
├── web/
│   ├── index.html            # Single-page responsive UI for all 6 modules
│   ├── css/style.css         # Blue, white, and light-grey library styling
│   └── js/app.js             # Fetch API calls connecting frontend to Java backend
├── run.bat                   # One-click Windows compile & run script
└── README.md
```

---

## Prerequisites

1. **Java Development Kit (JDK 17 or higher)**
   - Recommended: Microsoft Build of OpenJDK 21 or Eclipse Temurin JDK 21.
   - Verify installation in PowerShell / Command Prompt:
     ```powershell
     java -version
     javac -version
     ```
2. **Visual Studio Code** with the **Extension Pack for Java** (`vscjava.vscode-java-pack`).
3. **SQLite JDBC JARs** in `lib/` (no separate database server installation required!).

---

## How to Open and Run in VS Code

1. Open **VS Code** -> **File** -> **Open Folder...** -> select `LibraryManagementSystem`.
2. If prompted, install the recommended **Extension Pack for Java**.
3. Wait a few seconds for VS Code Java Language Support to load `src/` and `lib/*.jar`.
4. Open `src/com/library/Main.java` and click the **Run** button above `main()` (or press **F5**).
5. When the terminal shows:
   ```text
   Library Management System is running!
   Open in browser: https://librarymanagementsystem-f4pc.onrender.com/
   ```
   open https://librarymanagementsystem-f4pc.onrender.com/

### Alternative: Run from Terminal (Windows)

Double-click `run.bat` or run:

```cmd
run.bat
```

---

## How Frontend Connects to Java Backend

- `Main.java` starts Java's built-in `HttpServer` on port `8080`.
- Visiting `http://localhost:8080/` serves `web/index.html`, `web/css/style.css`, and `web/js/app.js`.
- `web/js/app.js` uses the browser `fetch()` API to send/receive JSON data:
  - `GET  /api/dashboard` -> Live counts of total books, issued books, available books.
  - `GET  /api/books?q=...` -> Lists or searches books by title, author, or ID.
  - `POST /api/books` -> Adds a new book to SQLite.
  - `POST /api/issue` -> Issues a book and decrements `available_copies` in a SQL transaction.
  - `GET  /api/issues` -> Fetches issued/returned transaction history.
  - `POST /api/return` -> Marks a book as returned and increments `available_copies`.
  - `GET  /api/students` & `POST /api/students` -> Lists and registers students.
