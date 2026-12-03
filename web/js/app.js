// ============================================================
// Library Management System - Frontend JavaScript
// Connects to the Core Java HTTP Server via Fetch REST APIs
// ============================================================

let cachedBooks = [];
let cachedStudents = [];

document.addEventListener("DOMContentLoaded", () => {
    setupNavigation();
    setupForms();
    setupSearchAndFilters();
    refreshAllData();
});

// ==================== NAVIGATION ====================

function setupNavigation() {
    const navButtons = document.querySelectorAll(".nav-btn");
    const navLinks = document.getElementById("navLinks");
    const menuToggle = document.getElementById("menuToggle");

    navButtons.forEach(btn => {
        btn.addEventListener("click", () => {
            showSection(btn.dataset.section);
            navLinks.classList.remove("open");
            menuToggle.setAttribute("aria-expanded", "false");
        });
    });

    document.querySelectorAll("[data-jump]").forEach(btn => {
        btn.addEventListener("click", () => showSection(btn.dataset.jump));
    });

    document.querySelector(".brand").addEventListener("click", (e) => {
        e.preventDefault();
        showSection("home");
    });

    menuToggle.addEventListener("click", () => {
        const isOpen = navLinks.classList.toggle("open");
        menuToggle.setAttribute("aria-expanded", String(isOpen));
    });
}

function showSection(sectionId) {
    document.querySelectorAll(".page-section").forEach(sec => {
        sec.classList.toggle("active", sec.id === sectionId);
    });
    document.querySelectorAll(".nav-btn").forEach(btn => {
        btn.classList.toggle("active", btn.dataset.section === sectionId);
    });
}

// ==================== API HELPER ====================

async function apiRequest(url, options = {}) {
    const response = await fetch(url, {
        headers: { "Content-Type": "application/json" },
        ...options
    });
    const data = await response.json();
    if (!response.ok) {
        throw new Error(data.error || "Request failed.");
    }
    return data;
}

async function refreshAllData() {
    await Promise.all([
        loadDashboard(),
        loadBooks(document.getElementById("bookSearchInput").value),
        loadIssues(),
        loadStudents()
    ]);
}

// ==================== DASHBOARD ====================

async function loadDashboard() {
    try {
        const stats = await apiRequest("/api/dashboard");
        document.getElementById("statTotalBooks").textContent = stats.totalBooks;
        document.getElementById("statTotalTitles").textContent = `${stats.totalTitles} unique titles`;
        document.getElementById("statIssuedBooks").textContent = stats.issuedBooks;
        document.getElementById("statAvailableBooks").textContent = stats.availableBooks;
    } catch (err) {
        showToast(err.message, "error");
    }
}

// ==================== BOOKS ====================

async function loadBooks(searchQuery = "") {
    try {
        const url = searchQuery.trim()
            ? `/api/books?q=${encodeURIComponent(searchQuery.trim())}`
            : "/api/books";
        const books = await apiRequest(url);
        if (!searchQuery.trim()) {
            cachedBooks = books;
            renderQuickAvailableBooks(books);
        }
        renderBooksTable(books);
    } catch (err) {
        showToast(err.message, "error");
    }
}

function renderBooksTable(books) {
    const tbody = document.getElementById("booksTableBody");
    if (!books.length) {
        tbody.innerHTML = `<tr><td colspan="7" class="empty-cell">No books found.</td></tr>`;
        return;
    }

    tbody.innerHTML = books.map(book => {
        const availableBadge = book.availableCopies > 0
            ? `<span class="badge badge-available">Available</span>`
            : `<span class="badge badge-unavailable">Out of Stock</span>`;

        return `
            <tr>
                <td><strong>${escapeHtml(book.bookId)}</strong></td>
                <td>${escapeHtml(book.title)}</td>
                <td>${escapeHtml(book.author)}</td>
                <td>${escapeHtml(book.category)}</td>
                <td>${book.totalCopies}</td>
                <td><strong>${book.availableCopies}</strong></td>
                <td>${availableBadge}</td>
            </tr>
        `;
    }).join("");
}

function renderQuickAvailableBooks(books) {
    const tbody = document.getElementById("quickAvailableBooks");
    const available = books.filter(b => b.availableCopies > 0);
    if (!available.length) {
        tbody.innerHTML = `<tr><td colspan="3" class="empty-cell">No books currently available.</td></tr>`;
        return;
    }

    tbody.innerHTML = available.map(book => `
        <tr class="clickable-row" onclick="selectBookForIssue('${escapeHtml(book.bookId)}')">
            <td><strong>${escapeHtml(book.bookId)}</strong></td>
            <td>${escapeHtml(book.title)}</td>
            <td><span class="badge badge-available">${book.availableCopies} left</span></td>
        </tr>
    `).join("");
}

function selectBookForIssue(bookId) {
    const input = document.getElementById("issueBookId");
    input.value = bookId;
    updateIssueBookPreview();
}

function updateIssueBookPreview() {
    const id = document.getElementById("issueBookId").value.trim().toUpperCase();
    const preview = document.getElementById("issueBookPreview");
    if (!id) {
        preview.textContent = "";
        return;
    }
    const match = cachedBooks.find(b => b.bookId.toUpperCase() === id);
    if (match) {
        preview.textContent = `${match.title} by ${match.author} (${match.availableCopies} of ${match.totalCopies} available)`;
    } else {
        preview.textContent = "Book ID not found in catalog yet.";
    }
}

// ==================== ISSUE & RETURN ====================

async function loadIssues() {
    try {
        const showAll = document.getElementById("showAllIssuesToggle").checked;
        const allIssues = await apiRequest("/api/issues");
        const activeIssues = allIssues.filter(item => item.status === "ISSUED");

        renderHomeIssuedTable(activeIssues);
        renderReturnTable(showAll ? allIssues : activeIssues);
    } catch (err) {
        showToast(err.message, "error");
    }
}

function renderHomeIssuedTable(activeIssues) {
    const tbody = document.getElementById("homeIssuedBody");
    if (!activeIssues.length) {
        tbody.innerHTML = `<tr><td colspan="6" class="empty-cell">No books are currently issued.</td></tr>`;
        return;
    }

    tbody.innerHTML = activeIssues.slice(0, 6).map(item => `
        <tr>
            <td>#${item.issueId}</td>
            <td><strong>${escapeHtml(item.bookId)}</strong></td>
            <td>${escapeHtml(item.bookTitle)}</td>
            <td>${escapeHtml(item.studentName)}</td>
            <td>${escapeHtml(item.issueDate)}</td>
            <td><span class="badge badge-issued">${escapeHtml(item.status)}</span></td>
        </tr>
    `).join("");
}

function renderReturnTable(records) {
    const tbody = document.getElementById("returnTableBody");
    if (!records.length) {
        tbody.innerHTML = `<tr><td colspan="8" class="empty-cell">No matching issue records found.</td></tr>`;
        return;
    }

    tbody.innerHTML = records.map(item => {
        const isIssued = item.status === "ISSUED";
        const statusBadge = isIssued
            ? `<span class="badge badge-issued">ISSUED</span>`
            : `<span class="badge badge-returned">RETURNED</span>`;
        const actionBtn = isIssued
            ? `<button class="btn btn-primary btn-sm" onclick="returnByIssueId(${item.issueId})">Return Book</button>`
            : `<span class="muted">Completed</span>`;

        return `
            <tr>
                <td>#${item.issueId}</td>
                <td><strong>${escapeHtml(item.bookId)}</strong></td>
                <td>${escapeHtml(item.bookTitle)}</td>
                <td>${escapeHtml(item.studentName)}</td>
                <td>${escapeHtml(item.issueDate)}</td>
                <td>${item.returnDate ? escapeHtml(item.returnDate) : "-"}</td>
                <td>${statusBadge}</td>
                <td>${actionBtn}</td>
            </tr>
        `;
    }).join("");
}

async function returnByIssueId(issueId) {
    try {
        const res = await apiRequest("/api/return", {
            method: "POST",
            body: JSON.stringify({ issueId: String(issueId) })
        });
        showToast(res.message, "success");
        await refreshAllData();
    } catch (err) {
        showToast(err.message, "error");
    }
}

// ==================== STUDENTS ====================

async function loadStudents() {
    try {
        const students = await apiRequest("/api/students");
        cachedStudents = students;
        renderStudentsTable(students);
        populateStudentDropdown(students);
    } catch (err) {
        showToast(err.message, "error");
    }
}

function renderStudentsTable(students) {
    const tbody = document.getElementById("studentsTableBody");
    if (!students.length) {
        tbody.innerHTML = `<tr><td colspan="4" class="empty-cell">No students registered yet.</td></tr>`;
        return;
    }

    tbody.innerHTML = students.map(s => `
        <tr>
            <td><strong>${escapeHtml(s.studentId)}</strong></td>
            <td>${escapeHtml(s.name)}</td>
            <td>${escapeHtml(s.department)}</td>
            <td>${escapeHtml(s.contactNumber)}</td>
        </tr>
    `).join("");
}

function populateStudentDropdown(students) {
    const select = document.getElementById("issueStudentSelect");
    const options = students.map(s =>
        `<option value="${escapeHtml(s.studentId)}">${escapeHtml(s.name)} (${escapeHtml(s.studentId)})</option>`
    ).join("");
    select.innerHTML = `<option value="">-- Choose a registered student or type below --</option>${options}`;
}

// ==================== FORM SUBMISSIONS ====================

function setupForms() {
    // 1. Add Book Form
    document.getElementById("addBookForm").addEventListener("submit", async (e) => {
        e.preventDefault();
        const payload = {
            bookId: document.getElementById("bookId").value.trim(),
            title: document.getElementById("bookTitle").value.trim(),
            author: document.getElementById("bookAuthor").value.trim(),
            category: document.getElementById("bookCategory").value,
            totalCopies: document.getElementById("bookCopies").value
        };

        try {
            const res = await apiRequest("/api/books", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            showToast(res.message, "success");
            e.target.reset();
            await refreshAllData();
        } catch (err) {
            showToast(err.message, "error");
        }
    });

    // 2. Issue Book Form
    document.getElementById("issueStudentSelect").addEventListener("change", (e) => {
        const selected = cachedStudents.find(s => s.studentId === e.target.value);
        if (selected) {
            document.getElementById("issueStudentName").value = selected.name;
            document.getElementById("issueStudentId").value = selected.studentId;
        }
    });

    document.getElementById("issueBookId").addEventListener("input", updateIssueBookPreview);

    document.getElementById("issueBookForm").addEventListener("submit", async (e) => {
        e.preventDefault();
        const payload = {
            studentName: document.getElementById("issueStudentName").value.trim(),
            studentId: document.getElementById("issueStudentId").value.trim(),
            bookId: document.getElementById("issueBookId").value.trim()
        };

        try {
            const res = await apiRequest("/api/issue", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            showToast(res.message, "success");
            e.target.reset();
            document.getElementById("issueBookPreview").textContent = "";
            await refreshAllData();
        } catch (err) {
            showToast(err.message, "error");
        }
    });

    // 3. Return Book Form
    document.getElementById("returnBookForm").addEventListener("submit", async (e) => {
        e.preventDefault();
        const payload = {
            issueId: document.getElementById("returnIssueId").value.trim(),
            bookId: document.getElementById("returnBookId").value.trim(),
            studentName: document.getElementById("returnStudentName").value.trim()
        };

        try {
            const res = await apiRequest("/api/return", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            showToast(res.message, "success");
            e.target.reset();
            await refreshAllData();
        } catch (err) {
            showToast(err.message, "error");
        }
    });

    // 4. Add Student Form
    document.getElementById("addStudentForm").addEventListener("submit", async (e) => {
        e.preventDefault();
        const payload = {
            studentId: document.getElementById("studentId").value.trim(),
            name: document.getElementById("studentName").value.trim(),
            department: document.getElementById("studentDept").value,
            contactNumber: document.getElementById("studentContact").value.trim()
        };

        try {
            const res = await apiRequest("/api/students", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            showToast(res.message, "success");
            e.target.reset();
            await refreshAllData();
        } catch (err) {
            showToast(err.message, "error");
        }
    });
}

function setupSearchAndFilters() {
    const searchInput = document.getElementById("bookSearchInput");
    searchInput.addEventListener("input", () => {
        loadBooks(searchInput.value);
    });

    document.getElementById("clearSearchBtn").addEventListener("click", () => {
        searchInput.value = "";
        loadBooks("");
    });

    document.getElementById("showAllIssuesToggle").addEventListener("change", () => {
        loadIssues();
    });
}

// ==================== UTILITIES ====================

let toastTimer;
function showToast(message, type = "success") {
    const toast = document.getElementById("toast");
    toast.textContent = message;
    toast.className = `toast show ${type}`;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
        toast.className = "toast";
    }, 3500);
}

function escapeHtml(value) {
    if (value === null || value === undefined) return "";
    return String(value)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}
