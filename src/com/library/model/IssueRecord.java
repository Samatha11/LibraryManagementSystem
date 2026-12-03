package com.library.model;

/**
 * IssueRecord class stores details of a book issued to a student.
 * Tracks issue ID, book details, student details, dates, and return status.
 */
public class IssueRecord {
    private int issueId;
    private String bookId;
    private String bookTitle;
    private String studentName;
    private String studentId;
    private String issueDate;
    private String returnDate;
    private String status;

    public IssueRecord() {
    }

    public IssueRecord(int issueId, String bookId, String bookTitle, String studentName,
                       String studentId, String issueDate, String returnDate, String status) {
        this.issueId = issueId;
        this.bookId = bookId;
        this.bookTitle = bookTitle;
        this.studentName = studentName;
        this.studentId = studentId;
        this.issueDate = issueDate;
        this.returnDate = returnDate;
        this.status = status;
    }

    public int getIssueId() {
        return issueId;
    }

    public void setIssueId(int issueId) {
        this.issueId = issueId;
    }

    public String getBookId() {
        return bookId;
    }

    public void setBookId(String bookId) {
        this.bookId = bookId;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public String getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(String issueDate) {
        this.issueDate = issueDate;
    }

    public String getReturnDate() {
        return returnDate;
    }

    public void setReturnDate(String returnDate) {
        this.returnDate = returnDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
