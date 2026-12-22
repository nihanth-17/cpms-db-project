# CPMS — College Placement Management System

A Java console application backed by MySQL (`cpms_db`) for managing college placement records, job postings, student eligibility, and job applications using JDBC.

## ✨ Features

- **Student Registration (Transactional)**
  - Registers a student profile (name, department), 6 semester marks, and technical skills.
  - Uses database transactions (`commit` / `rollback`) and JDBC batch inserts so partial data is never saved.
- **Admin Menu**
  - View all registered students along with their semester marks and skills.
  - Post new job openings with company name, job title, and minimum average percentage.
  - View all jobs and all submitted applications.
  - Update application status (`SELECTED` or `REJECTED` — only for `PENDING` applications).
  - View summary reports (total students, jobs, applications, and status breakdown).
- **Student Menu**
  - View personal profile, semester percentages, and skills.
  - Browse available jobs with an automatic **ELIGIBLE / NOT ELIGIBLE** indicator based on average percentage.
  - Apply to jobs with eligibility enforcement and duplicate-application prevention.
  - Track submitted applications and their statuses.

## 🛠️ Tech Stack

- **Language:** Java 22 (see `.settings/org.eclipse.jdt.core.prefs`)
- **Database:** MySQL
- **Connectivity:** JDBC (`java.sql`, configured in `module-info.java`)
- **IDE:** Eclipse (UTF-8 encoded workspace)

## 📋 Prerequisites

- JDK 22 installed
- MySQL Server running locally (default port `3306`)
- MySQL Connector/J (`mysql-connector-j-8.x.jar`) added to the project's module path

## 🗄️ Database Setup

Run the following SQL script in MySQL to create the database and tables:

```sql
CREATE DATABASE IF NOT EXISTS cpms_db;
USE cpms_db;

CREATE TABLE IF NOT EXISTS students (
    student_id   INT AUTO_INCREMENT PRIMARY KEY,
    student_name VARCHAR(100) NOT NULL,
    department   VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS student_semester_marks (
    student_id   INT NOT NULL,
    semester_no  INT NOT NULL,
    percentage   INT NOT NULL,
    PRIMARY KEY (student_id, semester_no),
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS student_skills (
    student_id INT NOT NULL,
    skill      VARCHAR(50) NOT NULL,
    PRIMARY KEY (student_id, skill),
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS jobs (
    job_id         INT AUTO_INCREMENT PRIMARY KEY,
    company_name   VARCHAR(100) NOT NULL,
    job_title      VARCHAR(100) NOT NULL,
    min_percentage DOUBLE NOT NULL
);

CREATE TABLE IF NOT EXISTS job_applications (
    application_id     INT AUTO_INCREMENT PRIMARY KEY,
    student_id         INT NOT NULL,
    job_id             INT NOT NULL,
    application_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    UNIQUE KEY uq_student_job (student_id, job_id),
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    FOREIGN KEY (job_id)     REFERENCES jobs(job_id)         ON DELETE CASCADE
);
