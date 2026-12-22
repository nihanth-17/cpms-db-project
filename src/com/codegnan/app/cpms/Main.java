package com.codegnan.app.cpms;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Scanner;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws SQLException {
        Scanner sc = new Scanner(System.in);

        // ---- DB configuration (adjust to your MySQL setup) ----
        String url = "jdbc:mysql://localhost:3306/cpms_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
        Properties props = new Properties();
        props.setProperty("user", "root");
        props.setProperty("password", "Thor@1017"); // change to your MySQL password

        Connection connection = null;

        try {
            // Establish connection once; reused across menus
            connection = DriverManager.getConnection(url, props);
            System.out.println("Connected to database.");
        } catch (SQLException e) {
            System.out.println("DB connection failed: " + e.getMessage());
            sc.close();
            return;
        }

        boolean running = true;
        while (running) {
            System.out.println("\n===== MAIN MENU =====");
            System.out.println("1. Register student");
            System.out.println("2. Admin menu");
            System.out.println("3. Student menu");
            System.out.println("0. Exit");
            System.out.print("Enter choice: ");

            int choice;
            try {
                choice = Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException ex) {
                System.out.println("Invalid choice. Enter a number.");
                continue;
            }

            switch (choice) {
                case 1: {
                    // ---------------- Register Student (transaction) ----------------
                    System.out.print("Student name: ");
                    String name = sc.nextLine().trim();
                    if (name.isEmpty()) {
                        System.out.println("Name cannot be blank.");
                        break;
                    }

                    System.out.print("Department: ");
                    String dept = sc.nextLine().trim();
                    if (dept.isEmpty()) {
                        System.out.println("Department cannot be blank.");
                        break;
                    }

                    int[] marks = new int[6];
                    boolean marksOk = true;
                    for (int i = 0; i < 6; i++) {
                        System.out.print("Semester " + (i + 1) + " percentage (0-100): ");
                        try {
                            marks[i] = Integer.parseInt(sc.nextLine().trim());
                        } catch (NumberFormatException ex) {
                            System.out.println("Invalid mark. Registration aborted.");
                            marksOk = false;
                            break;
                        }
                        if (marks[i] < 0 || marks[i] > 100) {
                            System.out.println("Mark must be 0-100. Registration aborted.");
                            marksOk = false;
                            break;
                        }
                    }
                    if (!marksOk) break;

                    System.out.print("Skills (comma-separated, e.g., java,sql): ");
                    String skillLine = sc.nextLine().trim();
                    Set<String> skills = new HashSet<>();
                    if (!skillLine.isEmpty()) {
                        for (String s : skillLine.split(",")) {
                            String trimmed = s.trim();
                            if (!trimmed.isEmpty()) {
                                skills.add(trimmed.toUpperCase(Locale.ROOT));
                            }
                        }
                    }

                    int studentId = -1;
                    try {
                        connection.setAutoCommit(false);

                        // Insert student
                        String studentSql = "INSERT INTO students(student_name, department) VALUES (?, ?)";
                        try (PreparedStatement ps = connection.prepareStatement(
                                studentSql, Statement.RETURN_GENERATED_KEYS)) {
                            ps.setString(1, name);
                            ps.setString(2, dept);
                            ps.executeUpdate();
                            try (ResultSet keys = ps.getGeneratedKeys()) {
                                if (keys.next()) {
                                    studentId = keys.getInt(1);
                                } else {
                                    throw new SQLException("Student ID not generated");
                                }
                            }
                        }

                        // Batch insert semester marks
                        String marksSql = "INSERT INTO student_semester_marks(student_id, semester_no, percentage) VALUES (?, ?, ?)";
                        try (PreparedStatement ps = connection.prepareStatement(marksSql)) {
                            for (int i = 0; i < 6; i++) {
                                ps.setInt(1, studentId);
                                ps.setInt(2, i + 1);
                                ps.setInt(3, marks[i]);
                                ps.addBatch();
                            }
                            ps.executeBatch();
                        }

                        // Batch insert unique skills
                        if (!skills.isEmpty()) {
                            String skillSql = "INSERT INTO student_skills(student_id, skill) VALUES (?, ?)";
                            try (PreparedStatement ps = connection.prepareStatement(skillSql)) {
                                for (String skill : skills) {
                                    ps.setInt(1, studentId);
                                    ps.setString(2, skill);
                                    ps.addBatch();
                                }
                                ps.executeBatch();
                            }
                        }

                        connection.commit();
                        System.out.println("Student saved successfully. Generated ID: " + studentId);
                    } catch (SQLException ex) {
                        try {
                            connection.rollback();
                        } catch (SQLException rb) {
                            System.out.println("Rollback failed: " + rb.getMessage());
                        }
                        System.out.println("Registration failed: " + ex.getMessage());
                    } finally {
                        try {
                            connection.setAutoCommit(true);
                        } catch (SQLException ignore) { }
                    }
                    break;
                }

                case 2: {
                    // ---------------- Admin Menu ----------------
                    boolean adminLoop = true;
                    while (adminLoop) {
                        System.out.println("\n===== ADMIN MENU =====");
                        System.out.println("1. View all students");
                        System.out.println("2. Add a job");
                        System.out.println("3. View all jobs");
                        System.out.println("4. View all applications");
                        System.out.println("5. Update application status");
                        System.out.println("6. View reports");
                        System.out.println("0. Back to main menu");
                        System.out.print("Enter choice: ");

                        int ac;
                        try {
                            ac = Integer.parseInt(sc.nextLine().trim());
                        } catch (NumberFormatException ex) {
                            System.out.println("Invalid choice.");
                            continue;
                        }

                        switch (ac) {
                            case 1: {
                                // View all students with marks & skills
                                String sql = "SELECT student_id, student_name, department FROM students ORDER BY student_id";
                                try (PreparedStatement ps = connection.prepareStatement(sql);
                                     ResultSet rs = ps.executeQuery()) {
                                    boolean found = false;
                                    while (rs.next()) {
                                        found = true;
                                        int sid = rs.getInt("student_id");
                                        String sname = rs.getString("student_name");
                                        String sdept = rs.getString("department");
                                        System.out.println("\nStudent ID: " + sid + " | " + sname + " | " + sdept);

                                        // Marks
                                        try (PreparedStatement mps = connection.prepareStatement(
                                                "SELECT semester_no, percentage FROM student_semester_marks WHERE student_id=? ORDER BY semester_no")) {
                                            mps.setInt(1, sid);
                                            try (ResultSet mrs = mps.executeQuery()) {
                                                StringBuilder sb = new StringBuilder("  Marks: ");
                                                boolean first = true;
                                                while (mrs.next()) {
                                                    if (!first) sb.append(", ");
                                                    sb.append("Sem").append(mrs.getInt(1)).append("=").append(mrs.getInt(2));
                                                    first = false;
                                                }
                                                System.out.println(sb);
                                            }
                                        }

                                        // Skills
                                        try (PreparedStatement kps = connection.prepareStatement(
                                                "SELECT skill FROM student_skills WHERE student_id=? ORDER BY skill")) {
                                            kps.setInt(1, sid);
                                            try (ResultSet krs = kps.executeQuery()) {
                                                StringBuilder sb = new StringBuilder("  Skills: ");
                                                boolean first = true;
                                                while (krs.next()) {
                                                    if (!first) sb.append(", ");
                                                    sb.append(krs.getString(1));
                                                    first = false;
                                                }
                                                if (first) sb.append("(none)");
                                                System.out.println(sb);
                                            }
                                        }
                                    }
                                    if (!found) System.out.println("No records found.");
                                } catch (SQLException ex) {
                                    System.out.println("Query failed: " + ex.getMessage());
                                }
                                break;
                            }

                            case 2: {
                                // Add a job
                                System.out.print("Company name: ");
                                String company = sc.nextLine().trim();
                                System.out.print("Job title: ");
                                String title = sc.nextLine().trim();
                                if (company.isEmpty() || title.isEmpty()) {
                                    System.out.println("Company and title cannot be blank.");
                                    break;
                                }
                                double minPct;
                                System.out.print("Minimum average percentage (0-100): ");
                                try {
                                    minPct = Double.parseDouble(sc.nextLine().trim());
                                } catch (NumberFormatException ex) {
                                    System.out.println("Invalid percentage.");
                                    break;
                                }
                                if (minPct < 0 || minPct > 100) {
                                    System.out.println("Percentage must be 0-100.");
                                    break;
                                }
                                String sql = "INSERT INTO jobs(company_name, job_title, min_percentage) VALUES (?, ?, ?)";
                                try (PreparedStatement ps = connection.prepareStatement(
                                        sql, Statement.RETURN_GENERATED_KEYS)) {
                                    ps.setString(1, company);
                                    ps.setString(2, title);
                                    ps.setDouble(3, minPct);
                                    ps.executeUpdate();
                                    try (ResultSet keys = ps.getGeneratedKeys()) {
                                        if (keys.next()) {
                                            System.out.println("Job added. Generated Job ID: " + keys.getInt(1));
                                        }
                                    }
                                } catch (SQLException ex) {
                                    System.out.println("Failed to add job: " + ex.getMessage());
                                }
                                break;
                            }

                            case 3: {
                                // View all jobs
                                String sql = "SELECT job_id, company_name, job_title, min_percentage FROM jobs ORDER BY job_id";
                                try (PreparedStatement ps = connection.prepareStatement(sql);
                                     ResultSet rs = ps.executeQuery()) {
                                    boolean found = false;
                                    System.out.println("\n--- Jobs ---");
                                    while (rs.next()) {
                                        found = true;
                                        System.out.println("Job ID: " + rs.getInt("job_id")
                                                + " | " + rs.getString("company_name")
                                                + " | " + rs.getString("job_title")
                                                + " | Min%: " + rs.getDouble("min_percentage"));
                                    }
                                    if (!found) System.out.println("No records found.");
                                } catch (SQLException ex) {
                                    System.out.println("Query failed: " + ex.getMessage());
                                }
                                break;
                            }

                            case 4: {
                                // View all applications
                                String sql = "SELECT a.application_id, a.student_id, s.student_name, "
                                        + "a.job_id, j.company_name, j.job_title, a.application_status "
                                        + "FROM job_applications a "
                                        + "JOIN students s ON s.student_id = a.student_id "
                                        + "JOIN jobs j ON j.job_id = a.job_id "
                                        + "ORDER BY a.application_id";
                                try (PreparedStatement ps = connection.prepareStatement(sql);
                                     ResultSet rs = ps.executeQuery()) {
                                    boolean found = false;
                                    System.out.println("\n--- All Applications ---");
                                    while (rs.next()) {
                                        found = true;
                                        System.out.println("App ID: " + rs.getInt("application_id")
                                                + " | Student: " + rs.getInt("student_id") + "-" + rs.getString("student_name")
                                                + " | Job: " + rs.getInt("job_id") + "-" + rs.getString("company_name")
                                                + " / " + rs.getString("job_title")
                                                + " | Status: " + rs.getString("application_status"));
                                    }
                                    if (!found) System.out.println("No records found.");
                                } catch (SQLException ex) {
                                    System.out.println("Query failed: " + ex.getMessage());
                                }
                                break;
                            }

                            case 5: {
                                // Update application status
                                System.out.print("Application ID: ");
                                int appId;
                                try {
                                    appId = Integer.parseInt(sc.nextLine().trim());
                                } catch (NumberFormatException ex) {
                                    System.out.println("Invalid application ID.");
                                    break;
                                }
                                System.out.print("New status (SELECTED/REJECTED): ");
                                String status = sc.nextLine().trim().toUpperCase(Locale.ROOT);
                                if (!status.equals("SELECTED") && !status.equals("REJECTED")) {
                                    System.out.println("Status must be SELECTED or REJECTED.");
                                    break;
                                }
                                String sql = "UPDATE job_applications SET application_status=? "
                                        + "WHERE application_id=? AND application_status='PENDING'";
                                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                                    ps.setString(1, status);
                                    ps.setInt(2, appId);
                                    int updated = ps.executeUpdate();
                                    if (updated == 1) {
                                        System.out.println("Application " + appId + " updated to " + status);
                                    } else {
                                        System.out.println("No pending application found with ID " + appId);
                                    }
                                } catch (SQLException ex) {
                                    System.out.println("Update failed: " + ex.getMessage());
                                }
                                break;
                            }

                            case 6: {
                                // Reports
                                int totalStudents = 0, totalJobs = 0, totalApps = 0;
                                String totalsSql = "SELECT "
                                        + "(SELECT COUNT(*) FROM students) AS total_students, "
                                        + "(SELECT COUNT(*) FROM jobs) AS total_jobs, "
                                        + "(SELECT COUNT(*) FROM job_applications) AS total_applications";
                                try (PreparedStatement ps = connection.prepareStatement(totalsSql);
                                     ResultSet rs = ps.executeQuery()) {
                                    if (rs.next()) {
                                        totalStudents = rs.getInt("total_students");
                                        totalJobs = rs.getInt("total_jobs");
                                        totalApps = rs.getInt("total_applications");
                                    }
                                } catch (SQLException ex) {
                                    System.out.println("Report totals failed: " + ex.getMessage());
                                }

                                int pending = 0, selected = 0, rejected = 0;
                                String grpSql = "SELECT application_status, COUNT(*) AS c "
                                        + "FROM job_applications GROUP BY application_status";
                                try (PreparedStatement ps = connection.prepareStatement(grpSql);
                                     ResultSet rs = ps.executeQuery()) {
                                    while (rs.next()) {
                                        String st = rs.getString("application_status");
                                        int c = rs.getInt("c");
                                        if ("PENDING".equals(st)) pending = c;
                                        else if ("SELECTED".equals(st)) selected = c;
                                        else if ("REJECTED".equals(st)) rejected = c;
                                    }
                                } catch (SQLException ex) {
                                    System.out.println("Report grouping failed: " + ex.getMessage());
                                }

                                System.out.println("\n--- REPORTS ---");
                                System.out.println("Total Students     : " + totalStudents);
                                System.out.println("Total Jobs         : " + totalJobs);
                                System.out.println("Total Applications : " + totalApps);
                                System.out.println("PENDING            : " + pending);
                                System.out.println("SELECTED           : " + selected);
                                System.out.println("REJECTED           : " + rejected);
                                break;
                            }

                            case 0: {
                                adminLoop = false;
                                break;
                            }

                            default:
                                System.out.println("Invalid admin choice.");
                        }
                    }
                    break;
                }

                case 3: {
                    // ---------------- Student Menu ----------------
                    System.out.print("Enter your student ID: ");
                    int sid;
                    try {
                        sid = Integer.parseInt(sc.nextLine().trim());
                    } catch (NumberFormatException ex) {
                        System.out.println("Invalid student ID.");
                        break;
                    }

                    // Verify student exists
                    boolean exists = false;
                    try (PreparedStatement ps = connection.prepareStatement(
                            "SELECT student_name FROM students WHERE student_id=?")) {
                        ps.setInt(1, sid);
                        try (ResultSet rs = ps.executeQuery()) {
                            exists = rs.next();
                        }
                    } catch (SQLException ex) {
                        System.out.println("Check failed: " + ex.getMessage());
                        break;
                    }
                    if (!exists) {
                        System.out.println("Student not found with ID " + sid);
                        break;
                    }

                    boolean studentLoop = true;
                    while (studentLoop) {
                        System.out.println("\n===== STUDENT MENU (ID " + sid + ") =====");
                        System.out.println("1. View my profile");
                        System.out.println("2. View jobs");
                        System.out.println("3. Apply for a job");
                        System.out.println("4. View my applications");
                        System.out.println("0. Back to main menu");
                        System.out.print("Enter choice: ");

                        int scChoice;
                        try {
                            scChoice = Integer.parseInt(sc.nextLine().trim());
                        } catch (NumberFormatException ex) {
                            System.out.println("Invalid choice.");
                            continue;
                        }

                        switch (scChoice) {
                            case 1: {
                                // View profile
                                String sql = "SELECT student_name, department FROM students WHERE student_id=?";
                                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                                    ps.setInt(1, sid);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        if (rs.next()) {
                                            System.out.println("\n--- My Profile ---");
                                            System.out.println("Student ID : " + sid);
                                            System.out.println("Name       : " + rs.getString("student_name"));
                                            System.out.println("Department : " + rs.getString("department"));
                                        }
                                    }
                                }
                                // Marks
                                try (PreparedStatement ps = connection.prepareStatement(
                                        "SELECT semester_no, percentage FROM student_semester_marks WHERE student_id=? ORDER BY semester_no")) {
                                    ps.setInt(1, sid);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        System.out.print("Marks      : ");
                                        boolean first = true;
                                        while (rs.next()) {
                                            if (!first) System.out.print(", ");
                                            System.out.print("Sem" + rs.getInt(1) + "=" + rs.getInt(2));
                                            first = false;
                                        }
                                        System.out.println();
                                    }
                                }
                                // Skills
                                try (PreparedStatement ps = connection.prepareStatement(
                                        "SELECT skill FROM student_skills WHERE student_id=? ORDER BY skill")) {
                                    ps.setInt(1, sid);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        System.out.print("Skills     : ");
                                        boolean first = true;
                                        while (rs.next()) {
                                            if (!first) System.out.print(", ");
                                            System.out.print(rs.getString(1));
                                            first = false;
                                        }
                                        if (first) System.out.print("(none)");
                                        System.out.println();
                                    }
                                }
                                break;
                            }

                            case 2: {
                                // View jobs (with eligibility hint)
                                // Get student's average
                                double avg = 0;
                                try (PreparedStatement ps = connection.prepareStatement(
                                        "SELECT AVG(percentage) AS avg_pct FROM student_semester_marks WHERE student_id=?")) {
                                    ps.setInt(1, sid);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        if (rs.next()) avg = rs.getDouble("avg_pct");
                                    }
                                }
                                System.out.printf("Your average: %.2f%%%n", avg);
                                String sql = "SELECT job_id, company_name, job_title, min_percentage FROM jobs ORDER BY job_id";
                                try (PreparedStatement ps = connection.prepareStatement(sql);
                                     ResultSet rs = ps.executeQuery()) {
                                    boolean found = false;
                                    System.out.println("\n--- Jobs ---");
                                    while (rs.next()) {
                                        found = true;
                                        double minPct = rs.getDouble("min_percentage");
                                        String eligible = avg >= minPct ? "ELIGIBLE" : "NOT ELIGIBLE";
                                        System.out.println("Job ID: " + rs.getInt("job_id")
                                                + " | " + rs.getString("company_name")
                                                + " | " + rs.getString("job_title")
                                                + " | Min%: " + minPct
                                                + " | " + eligible);
                                    }
                                    if (!found) System.out.println("No records found.");
                                }
                                break;
                            }

                            case 3: {
                                // Apply for a job
                                System.out.print("Enter Job ID to apply: ");
                                int jobId;
                                try {
                                    jobId = Integer.parseInt(sc.nextLine().trim());
                                } catch (NumberFormatException ex) {
                                    System.out.println("Invalid job ID.");
                                    break;
                                }

                                // Verify job exists and read min_percentage
                                double minPct = -1;
                                try (PreparedStatement ps = connection.prepareStatement(
                                        "SELECT min_percentage FROM jobs WHERE job_id=?")) {
                                    ps.setInt(1, jobId);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        if (rs.next()) minPct = rs.getDouble("min_percentage");
                                    }
                                }
                                if (minPct < 0) {
                                    System.out.println("Job not found.");
                                    break;
                                }

                                // Compute student's average
                                double avg = 0;
                                try (PreparedStatement ps = connection.prepareStatement(
                                        "SELECT AVG(percentage) AS avg_pct FROM student_semester_marks WHERE student_id=?")) {
                                    ps.setInt(1, sid);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        if (rs.next()) avg = rs.getDouble("avg_pct");
                                    }
                                }

                                if (avg < minPct) {
                                    System.out.printf("Not eligible. Your average %.2f < required %.2f%n", avg, minPct);
                                    break;
                                }

                                // Insert application; rely on UNIQUE constraint for duplicates
                                String sql = "INSERT INTO job_applications(student_id, job_id, application_status) VALUES (?, ?, 'PENDING')";
                                try (PreparedStatement ps = connection.prepareStatement(
                                        sql, Statement.RETURN_GENERATED_KEYS)) {
                                    ps.setInt(1, sid);
                                    ps.setInt(2, jobId);
                                    ps.executeUpdate();
                                    try (ResultSet keys = ps.getGeneratedKeys()) {
                                        if (keys.next()) {
                                            System.out.println("Application submitted. Application ID: " + keys.getInt(1));
                                        }
                                    }
                                } catch (SQLException ex) {
                                    // Check for duplicate key (MySQL error code 1062)
                                    if (ex.getErrorCode() == 1062) {
                                        System.out.println("You have already applied for this job.");
                                    } else {
                                        System.out.println("Application failed: " + ex.getMessage());
                                    }
                                }
                                break;
                            }

                            case 4: {
                                // View my applications
                                String sql = "SELECT a.application_id, j.job_title, j.company_name, a.application_status "
                                        + "FROM job_applications a "
                                        + "JOIN jobs j ON j.job_id = a.job_id "
                                        + "WHERE a.student_id=? ORDER BY a.application_id";
                                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                                    ps.setInt(1, sid);
                                    try (ResultSet rs = ps.executeQuery()) {
                                        boolean found = false;
                                        System.out.println("\n--- My Applications ---");
                                        while (rs.next()) {
                                            found = true;
                                            System.out.println("App ID: " + rs.getInt("application_id")
                                                    + " | " + rs.getString("company_name") + " / " + rs.getString("job_title")
                                                    + " | Status: " + rs.getString("application_status"));
                                        }
                                        if (!found) System.out.println("No records found.");
                                    }
                                } catch (SQLException ex) {
                                    System.out.println("Query failed: " + ex.getMessage());
                                }
                                break;
                            }

                            case 0: {
                                studentLoop = false;
                                break;
                            }

                            default:
                                System.out.println("Invalid student choice.");
                        }
                    }
                    break;
                }

                case 0: {
                    running = false;
                    break;
                }

                default:
                    System.out.println("Invalid main menu choice.");
            }
        }

        // Cleanup
        try {
            connection.close();
        } catch (SQLException ignore) { }
        sc.close();
        System.out.println("Goodbye!");
    }
}