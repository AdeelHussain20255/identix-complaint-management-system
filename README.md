# IDENTIX

<p align="center">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="assets/identix-hero.png">
    <source srcset="assets/identix-hero.gif" type="image/gif">
    <img src="assets/identix-hero.png" alt="IDENTIX — Report. Track. Resolve." width="1200">
  </picture>
</p>

<p align="center"><strong>Report. Track. Resolve.</strong></p>
<p align="center">Citizen Complaint Management System · Java Swing · MySQL 8 · JDBC</p>

<p align="center">
  <img alt="Java 11" src="https://img.shields.io/badge/Java-11-ED8B00?style=flat-square&logo=openjdk&logoColor=white">
  <img alt="MySQL 8.0.16+" src="https://img.shields.io/badge/MySQL-8.0.16%2B-4479A1?style=flat-square&logo=mysql&logoColor=white">
  <img alt="Java Swing" src="https://img.shields.io/badge/UI-Java%20Swing-1A3A5C?style=flat-square">
  <img alt="Apache Ant" src="https://img.shields.io/badge/Build-Apache%20Ant-B02B24?style=flat-square">
  <img alt="Apache NetBeans" src="https://img.shields.io/badge/IDE-Apache%20NetBeans-1B6AC6?style=flat-square">
</p>

## Academic project

| Item | Detail |
|---|---|
| Project | IDENTIX — Relational Database Driven Citizen Complaint Management System |
| University | Dawood University of Engineering & Technology |
| Department | Computer Science |
| Course | Database Systems (CS-2104) |
| Semester | Third semester |
| Lecturer | Engr. Poonam K.K |

**Group members**

| # | Name | Student ID | Role |
|---|---|---|---|
| 1 | Saim Arshad | 25F-CS-168 | Group Leader |
| 2 | Umayma Ahsan | 25F-CS-174 | Member |
| 3 | Muhammad Anas | 25F-CS-183 | Member |
| 4 | Mir M. Sarmad Ali | 25F-CS-149 | Member |
| 5 | Muhammad Ibrahim | 25F-CS-138 | Member |
| 6 | Adeel Hussain | 25F-CS-170 | Member |

## Table of Contents

- [Introduction](#introduction)
- [Problem statement](#problem-statement)
- [Objectives](#objectives)
- [Main features](#main-features)
  - [Citizen capabilities](#citizen-capabilities)
  - [Administrator capabilities](#administrator-capabilities)
- [How IDENTIX works](#how-identix-works)
- [System architecture](#system-architecture)
- [Technology stack](#technology-stack)
- [Requirements](#requirements)
- [Installation](#installation)
  - [1. Prerequisites](#1-prerequisites)
  - [2. Import the NetBeans project](#2-import-the-netbeans-project)
  - [3. Create and migrate the database](#3-create-and-migrate-the-database)
  - [4. Configure the database connection](#4-configure-the-database-connection)
  - [5. Optional: configure email](#5-optional-configure-email)
  - [6. Run the application](#6-run-the-application)
  - [7. Attachment backup and moving](#7-attachment-backup-and-moving)
  - [Setup troubleshooting](#setup-troubleshooting)
- [Demo accounts](#demo-accounts)
- [Complaint attachments](#complaint-attachments)
- [Database overview](#database-overview)
- [Database implementation](#database-implementation)
- [Testing status](#testing-status)
- [Project structure](#project-structure)
- [Documentation](#documentation)
- [Third-party libraries and licensing](#third-party-libraries-and-licensing)
- [Known limitations and future scope](#known-limitations-and-future-scope)

## Introduction

IDENTIX is a desktop Citizen Complaint Management System built for the Database
Systems course. Citizens register, submit complaints with optional photo or
video evidence, track progress, and receive in-app and email updates.
Administrators review department-scoped complaints, record remarks, change
status, inspect attachments, and generate PDF reports.

The application is a Java 11 Swing client that uses plain JDBC to talk to a
MySQL 8 database. It runs entirely on one local machine and is an
Ant/NetBeans project. It is not a web or cloud system.

## Problem statement

Complaint handling without a shared system tends to lose records, duplicate
work, and hide accountability. Citizens cannot reliably see who is handling
their case or why a decision was made, and departments cannot produce
consistent reports.

IDENTIX addresses this by:

- storing every complaint in a relational schema with enforced keys and status
  values;
- routing complaints to departments through controlled categories;
- recording every status change in an append-only audit table;
- giving citizens a tracking ID, notifications, and optional email updates;
- giving administrators department-scoped queues and PDF reports.

## Objectives

1. Design a normalized relational database for complaints, citizens,
   departments, categories, attachments, notifications, and audit history.
2. Enforce integrity with primary keys, foreign keys, unique keys, `CHECK`
   constraints, and `ENUM` values.
3. Separate citizen and administrator access with salted password hashing and
   department-based authorization.
4. Automate status history and `resolved_at` maintenance with database
   triggers.
5. Support optional local image/video evidence without storing media in MySQL.
6. Provide in-app notifications, email updates, and department-wise PDF reports.

## Main features

- Citizen self-registration and salted password authentication.
- Complaint submission with a unique tracking ID and optional media.
- Department-scoped administrator queue with status and remarks.
- Append-only complaint status history.
- In-app notification inbox with unread badge.
- Email notifications and administrator new-complaint alerts.
- Local JPG/JPEG/PNG preview and MP4 playback for administrators.
- Department-wise PDF reports with local save and overwrite protection.
- Statistics for citizens and complaints.

### Citizen capabilities

- Register and log in with an email address and password.
- View and edit profile details and change the password.
- Submit complaints with category, subject, description, and optional
  JPG/JPEG/PNG or MP4 files.
- Receive a tracking ID in the form `CMP-YYYY-NNNNNN`.
- List and track only their own complaints.
- Read and mark their own notifications.
- Receive email for complaint submission, status changes, and registration welcome.

### Administrator capabilities

- Log in as `SUPER_ADMIN` or `DEPT_OFFICER`.
- View all citizens for either role; officers are restricted to their own
  department for complaints, attachments, and reports.
- Search, add, edit, and deactivate citizens.
- Filter complaints by status and open a detail view.
- Change status and add remarks.
- Review attachments: images preview in the application; MP4 opens in the
  system player.
- View statistics.
- Generate a department-wise PDF report.

## How IDENTIX works

1. A citizen registers or logs in.
2. The citizen submits a complaint and optionally attaches media.
3. The complaint is inserted as `Pending`; MySQL assigns the numeric id and
   the application builds the tracking ID.
4. The category determines the department.
5. The submission notification is inserted in the same transaction; email is
   sent after commit.
6. An administrator updates the status; a trigger writes the history row, and
   the application adds a notification and sends an email.
7. The citizen tracks the complaint and its full history.

```mermaid
%% IDENTIX complaint lifecycle as implemented.
%% Evidence: ComplaintDAO.STATUSES, ComplaintDAO.submitComplaint,
%% ComplaintDAO.updateStatus, AdminComplaintsPanel action buttons,
%% database_setup.sql triggers trg_complaint_before_update and
%% trg_complaint_after_update.
stateDiagram-v2
    [*] --> Pending : submitComplaint inserts status 'Pending'

    Pending --> InProgress : admin selects In Progress
    Pending --> Resolved : admin selects Resolved
    Pending --> Rejected : admin selects Rejected

    InProgress --> Resolved : admin selects Resolved
    InProgress --> Rejected : admin selects Rejected

    Resolved --> InProgress : admin reopens
    Resolved --> Rejected : admin reclassifies

    Rejected --> InProgress : admin reopens
    Rejected --> Resolved : admin resolves

    state "In Progress" as InProgress

    note right of Pending
        updateStatus validates only that the new value is one of the
        four ENUM values. There is no enforced transition matrix.
        The UI always enables In Progress, Resolved and Rejected.
        Pending is normally assigned only by submitComplaint; the DAO
        itself would accept a direct call with 'Pending' as well.
    end note

    note left of Resolved
        trg_complaint_before_update sets resolved_at = NOW() when the
        status enters Resolved and clears it when it leaves Resolved.
        trg_complaint_after_update writes one history row only when
        OLD.status differs from NEW.status.
        Selecting the current status again (remark-only update) keeps
        the state, writes no history row and sends no notification or
        email.
    end note
```

## System architecture

```mermaid
%% IDENTIX system architecture.
%% Evidence: src/citizen/ui, src/citizen/dao, src/citizen/util,
%% src/citizen/model, database_setup.sql, notifications.sql,
%% complaint_attachments.sql, manifest.mf and project.properties.
flowchart TB

    subgraph PRESENTATION["Presentation layer - Java Swing on the EDT"]
        LOGIN["LoginFrame<br/>admin and citizen login tabs"]
        CITIZEN_UI["CitizenDashboardFrame<br/>profile, complaints, notifications,<br/>submit complaint, track complaint"]
        ADMIN_UI["AdminMainFrame<br/>citizens, complaints, statistics, reports"]
        DIALOGS["NotificationPanel<br/>AdminComplaintsPanel<br/>AdminReportsPanel"]
    end

    subgraph APPLICATION["Application layer - Java 11"]
        MODELS["Model classes<br/>Citizen, Admin, Complaint, StatusHistory,<br/>Notification, ComplaintAttachment,<br/>Department, ComplaintReportRow"]
        DAOS["DAO classes<br/>CitizenDAO, AdminDAO, ComplaintDAO,<br/>NotificationDAO, AttachmentDAO,<br/>ReportDAO, LookupDAO"]
        DB_MANAGER["DatabaseManager<br/>shared JDBC connection<br/>salted SHA-256 hashing"]
        ATTACH_SVC["AttachmentService<br/>validate and copy media"]
        PDF_SVC["ComplaintReportPdfGenerator<br/>Apache PDFBox"]
        MAIL_SVC["EmailService<br/>single daemon worker"]
        THEME["AppTheme<br/>palette, fonts, buttons"]
    end

    subgraph DATABASE["MySQL 8 - citizen_management"]
        TABLES["10 tables<br/>8 created by database_setup.sql<br/>2 created by migrations"]
        VIEWS["2 views<br/>vw_complaint_details<br/>vw_citizen_complaint_summary"]
        TRIGGERS["5 triggers<br/>status history, resolved_at,<br/>append-only audit guard"]
    end

    subgraph STORAGE["Local file system"]
        UPLOADS["uploads/tracking-id/<br/>JPG, JPEG, PNG, MP4"]
        PDF_OUT["User-selected PDF file"]
    end

    SMTP["Gmail SMTP<br/>optional, port 587, STARTTLS"]

    THEME -.-> LOGIN
    THEME -.-> CITIZEN_UI
    THEME -.-> ADMIN_UI

    LOGIN -->|"successful admin login"| ADMIN_UI
    LOGIN -->|"successful citizen login"| CITIZEN_UI

    CITIZEN_UI -->|"profile, submit, track"| DAOS
    ADMIN_UI -->|"citizens, complaints, reports"| DAOS
    DIALOGS -->|"queries and updates"| DAOS
    DAOS --> MODELS

    DAOS -->|"JDBC PreparedStatement"| DB_MANAGER
    DB_MANAGER -->|"one shared Connection"| TABLES
    TABLES -->|"triggers fire on insert/update"| TRIGGERS
    TABLES -->|"view definitions"| VIEWS
    VIEWS -->|"SELECT used by DAOs"| DAOS

    DAOS -->|"copy files and metadata"| ATTACH_SVC
    ATTACH_SVC -->|"write and read"| UPLOADS

    DAOS -->|"post-commit, asynchronous"| MAIL_SVC
    MAIL_SVC -->|"JavaMail 1.6.2"| SMTP

    ADMIN_UI -->|"department report rows"| PDF_SVC
    DAOS -->|"report query result"| PDF_SVC
    PDF_SVC -->|"temporary file then move"| PDF_OUT
```

- **Presentation** — Swing frames and panels on the Event Dispatch Thread.
- **Application** — DAOs, models, `AttachmentService`, `EmailService`, and the
  PDF generator.
- **Persistence** — one shared JDBC connection managed by `DatabaseManager`.
- **Database** — 10 tables, 2 views, and 5 triggers in MySQL 8.
- **Local storage** — complaint media under `uploads/<tracking-id>/` and
  user-selected PDF output.

## Technology stack

| Area | Technology |
|---|---|
| Language | Java 11 source/target |
| UI | Java Swing (AWT/Swing, no external UI framework) |
| Database | MySQL 8 (`citizen_management`), InnoDB, utf8mb4 |
| Database access | Plain JDBC with MySQL Connector/J 9.3.0 |
| Email | JavaMail 1.6.2 + Java Activation 1.2.0, Gmail SMTP, STARTTLS |
| PDF reports | Apache PDFBox 3.0.8 + PDFBox IO 3.0.8 + FontBox 3.0.8 + Commons Logging 1.4.0 |
| Fonts | Bundled DejaVu Sans regular/bold |
| Build | Apache Ant / NetBeans Ant project |
| IDE | Apache NetBeans |
| Database tool | MySQL Workbench |

No Maven, Gradle, Spring, ORM, connection pool, cloud storage, or media library
is used.

## Requirements

| Requirement | Notes |
|---|---|
| JDK 11 or newer | Bytecode targets Java 11. The build was verified with the NetBeans-bundled **JDK 26.0.1**; a Java 11 runtime has not been separately verified. |
| MySQL Server 8.0.16+ | `CHECK` constraints are enforced from MySQL 8.0.16. |
| Apache NetBeans | Ant project support is required. |
| Desktop environment | Java Swing plus a default media player for MP4 attachments. |

All seven runtime JARs are bundled in `lib/`; no dependency download is needed
for a normal setup.

## Installation

### 1. Prerequisites

1. Install a JDK (11 or newer) and Apache NetBeans.
2. Install MySQL Server 8.0.16 or newer and MySQL Workbench.
3. Start the MySQL server and keep the `root` password available.
4. Copy the project folder to the machine. The application runs from this
   folder.

### 2. Import the NetBeans project

1. Choose **File → Open Project** and select the `IDENTIX` folder. NetBeans
   detects the Ant project from `nbproject/`.
2. Open **Project Properties → Sources** and confirm the source/binary format
   is Java 11.
3. Confirm the compile classpath contains the seven bundled JARs:

   | JAR in `lib/` | Purpose |
   |---|---|
   | `mysql-connector-j-9.3.0.jar` | MySQL JDBC driver |
   | `javax.mail-1.6.2.jar` | JavaMail API |
   | `javax.activation-1.2.0.jar` | JavaBeans Activation Framework |
   | `pdfbox-3.0.8.jar` | PDF generation |
   | `pdfbox-io-3.0.8.jar` | PDFBox I/O |
   | `fontbox-3.0.8.jar` | Font support for PDFBox |
   | `commons-logging-1.4.0.jar` | Logging used by PDFBox |

   The same list is configured in `nbproject/project.properties` and
   `manifest.mf`.

4. If NetBeans reports broken JAR references (for example after moving the
   project), remove the broken entries and re-add the seven files from `lib/`
   with **Add JAR/Folder**.
5. Compiling with a newer JDK while targeting Java 11 may print a
   module-location warning. It is expected and is not a build failure.

### 3. Create and migrate the database

Open MySQL Workbench, connect to the local server, and run the scripts in this
order:

| # | Script | Required | Purpose |
|---|---|---|---|
| 1 | `database_setup.sql` | Fresh install only | Creates `citizen_management`, 8 tables, 5 triggers, 2 views, lookup data, and 4 admin accounts |
| 2 | admin_accounts.sql | Required | Provisions all seven standard demo administrator accounts (idempotent) |
| 3 | `notifications.sql` | Required | Creates the `notifications` table |
| 4 | `complaint_attachments.sql` | Required | Creates the `complaint_attachments` table |
| 4 | `sample_data.sql` | Optional | Inserts 4 demo citizens and 8 sample complaints |
| 5 | `report_queries.sql` | Optional | Read-only demonstration queries for reports/viva |

Important notes:

- `database_setup.sql` **creates** the database and does **not** drop an
  existing one, despite a stale header comment in the file. Run it only where
  `citizen_management` does not already exist; otherwise it fails at
  `CREATE DATABASE`.
- `database_setup.sql` does not create `notifications` or
  `complaint_attachments`. Both additive migrations are required.
- `notifications.sql` and `complaint_attachments.sql` use
  `CREATE TABLE IF NOT EXISTS` and are safe to re-run.
- `sample_data.sql` is not idempotent; run it once. Its rows are inserted
  directly with SQL, so they do not generate notifications or emails.
- `report_queries.sql` is read-only and is not part of application setup.
- No standard script deletes existing data. Back up before any manual reset.
- Personal test scripts are not part of the standard installation.

### 4. Configure the database connection

1. Copy `db.properties.example` to `db.properties` in the project root (next to
   `build.xml`).
2. Start from these example local settings:

   ```properties
   db.host=localhost
   db.port=3306
   db.name=citizen_management
   db.user=root
   db.password=atomix
   ```

   These values describe the local development example only. **Change them to
   match your own MySQL installation**, especially the username and password.

3. Keep `db.properties` private. It is git-ignored and contains local
   connection settings that must not be shared or committed.

Alternative configuration methods:

- `-Didentix.config=/path/to/db.properties`
- `db.properties` on the classpath
- `IDENTIX_DB_HOST`, `IDENTIX_DB_PORT`, `IDENTIX_DB_NAME`,
  `IDENTIX_DB_USER`, `IDENTIX_DB_PASSWORD`

### 5. Optional: configure email

Email is optional; in-app notifications work without it.

1. Copy `mail.properties.example` to `mail.properties` in the project root.
2. Set `mail.enabled=true` and provide a Gmail address and a 16-character Gmail
   **App Password** (not the normal account password).
3. Restart the application; configuration is cached at startup.
4. Keep `mail.properties` private; it is git-ignored.

Alternative configuration: `-Didentix.mail.config=/path/to/mail.properties`,
classpath lookup, or `IDENTIX_MAIL_*` environment variables.

Email is sent asynchronously after the database commit and is best-effort:
failures are logged and never roll back a complaint or status change.

### 6. Run the application

1. In NetBeans press **F6** (Run Project).
2. The working directory must be the project folder so `db.properties`,
   `mail.properties`, and `uploads/` resolve correctly.
3. The entry point is `citizen.ui.MainFrame`.

### 7. Attachment backup and moving

- `uploads/` is created automatically on the first attachment submission.
- MySQL stores only attachment metadata and a relative path.
- Back up `uploads/` separately from the database. Restoring MySQL alone leaves
  attachment rows pointing to missing files.
- Moving the application requires the database contents and the `uploads/`
  folder.
- `uploads/` is git-ignored and must never be committed.

### Setup troubleshooting

| Symptom | Likely cause and fix |
|---|---|
| `Unknown database 'citizen_management'` | Run `database_setup.sql`. |
| `Can't create database; database exists` | The setup script does not drop the database. Use a fresh MySQL instance or restore a backup; do not blindly drop live data. |
| `Table 'citizen_management.notifications' doesn't exist` | Run `notifications.sql`. |
| `Table 'citizen_management.complaint_attachments' doesn't exist` | Run `complaint_attachments.sql`. |
| `Access denied` or `Communications link failure` | MySQL is not running, or the host/port/user/password in `db.properties` is wrong. |
| Attachments missing after moving the project | The working directory changed, or `uploads/` was not copied. |
| MP4 does not open | The operating system has no default player associated with MP4. |
| Email is not sent | `mail.enabled` is false, the App Password is missing/wrong, or the application was not restarted. |
| NetBeans reports missing JARs | Remove the broken references and re-add the seven JARs from `lib/`. |
| Java 11 module-location warning | Expected when compiling with a newer JDK; not a build failure. |

## Demo accounts
The standard setup seeds seven administrator accounts via `admin_accounts.sql`.
Demo citizens appear only after running `sample_data.sql`.

| Role | Username | Password | Department |
|---|---|---|---|
| SUPER_ADMIN | `admin` | `admin123` | All departments (no department) |
| DEPT_OFFICER | `water_officer` | `officer123` | Water Supply |
| DEPT_OFFICER | `gas_officer` | `officer123` | Gas |
| DEPT_OFFICER | `electricity_officer` | `officer123` | Electricity |
| DEPT_OFFICER | `sanitation_officer` | `officer123` | Sanitation |
| DEPT_OFFICER | `roads_officer` | `officer123` | Roads & Infrastructure |
| DEPT_OFFICER | `general_officer` | `officer123` | General Administration |

All six officer accounts share the password `officer123`. The SUPER_ADMIN uses `admin123`.

**Important**: These are coursework/demo credentials only. **Must be changed
before any real deployment.**

**How to customize credentials**:
- **Before first run**: Edit `admin_accounts.sql` and change the username, password,
or salt in any of the seven `INSERT IGNORE` lines. The password hash must be
computed as `SHA2(UTF-8(salt + password), 256)` where salt is a 32-character
hex string.
- **After accounts are created**: To change a password, use a standalone SQL UPDATE
(outside `admin_accounts.sql`):
  ```sql
  UPDATE admins SET salt = 'new32hexsalt', password_hash = SHA2(UTF-8('new32hexsalt' + 'newpassword'), 256) WHERE username = 'water_officer';
  ```
- Rerunning `admin_accounts.sql` does NOT change existing accounts (due to
`INSERT IGNORE`).

- **Citizen accounts**: The four optional demo citizen accounts from
`sample_data.sql` (`ayesha@example.com`/etc. with `citizen123`) remain
separately documented and distinct from administrator accounts.

- **Password hashing**: Uses SHA-256(salt + password) matching the existing Java
algorithm. A new salt is 16 random bytes represented as 32 hex characters;
the hash is SHA-256 of the UTF-8 concatenation of salt + password.## Complaint attachments

Citizens may optionally attach evidence to a complaint.

| Kind | Formats | Limit |
|---|---|---|
| Image | JPG, JPEG, PNG | 5 MB per image |
| Video | MP4 | 25 MB per video |
| Per complaint | Up to 5 files | 50 MB combined |

- Use **Add Images / Videos** in the Submit Complaint tab. The table shows
  filename, type, and size; files can be removed before submission.
- Selected files are **copied**, never moved. Originals stay untouched.
- Stored layout: `uploads/<tracking-id>/attachment_01.jpg`,
  `attachment_02.mp4`, and so on.
- Stored paths are relative; absolute paths and paths escaping `uploads/` are
  rejected.
- Administrators see attachments in **View Detail**. Images preview inside the
  application; MP4 opens in the default player.
- Attachment access is department-scoped in `AttachmentDAO`, not only hidden in
  the UI.
- Validation checks extension, a basic file signature, readable non-empty
  content, per-file size, file count, and combined size. It does not fully
  decode or prove playability.
- Attachments are not embedded in PDF reports and are not uploaded to any cloud
  service.
- A hard crash between file copy and commit can leave an orphan folder; there
  is no automatic cleanup yet.

## Database overview

```mermaid
%% IDENTIX complete relational ER diagram.
%% Evidence: database_setup.sql (8 tables, 5 triggers, 2 views),
%% notifications.sql and complaint_attachments.sql (2 additive tables).
%% Cardinality notes: |o = zero or one, || = exactly one, o{ = zero or many.
erDiagram
    PROVINCES ||--o{ CITIES : "contains"

    CITIES |o--o{ CITIZENS : "city of"

    DEPARTMENTS ||--o{ CATEGORIES : "owns"

    DEPARTMENTS |o--o{ ADMINS : "employs"

    CITIZENS ||--o{ COMPLAINTS : "files"

    CATEGORIES ||--o{ COMPLAINTS : "classifies"

    ADMINS |o--o{ COMPLAINTS : "assigned to"

    COMPLAINTS ||--|{ COMPLAINT_STATUS_HISTORY : "logs"

    ADMINS |o--o{ COMPLAINT_STATUS_HISTORY : "changes"

    CITIZENS ||--o{ NOTIFICATIONS : "receives"

    COMPLAINTS |o--o{ NOTIFICATIONS : "references"

    COMPLAINTS ||--o{ COMPLAINT_ATTACHMENTS : "has"

    PROVINCES {
        INT province_id PK "UNSIGNED AUTO_INCREMENT"
        VARCHAR name UK "VARCHAR(50), NOT NULL, UNIQUE"
    }

    CITIES {
        INT city_id PK "AUTO_INCREMENT"
        VARCHAR name "VARCHAR(60), NOT NULL"
        INT province_id FK "UNSIGNED, NOT NULL, REFERENCES provinces"
    }

    DEPARTMENTS {
        INT dept_id PK "AUTO_INCREMENT"
        VARCHAR name UK "VARCHAR(80), NOT NULL, UNIQUE"
        VARCHAR description "VARCHAR(255), NULL"
        VARCHAR contact_email "VARCHAR(100), NULL"
    }

    CATEGORIES {
        INT category_id PK "AUTO_INCREMENT"
        VARCHAR name UK "VARCHAR(80), NOT NULL, UNIQUE"
        INT dept_id FK "NOT NULL, REFERENCES departments"
    }

    ADMINS {
        INT id PK "AUTO_INCREMENT"
        VARCHAR username UK "VARCHAR(50), NOT NULL, UNIQUE"
        CHAR password_hash "CHAR(64), SHA-256(salt + password)"
        CHAR salt "CHAR(32), 32 hex characters"
        VARCHAR full_name "VARCHAR(100), NOT NULL"
        VARCHAR email UK "VARCHAR(100), NOT NULL, UNIQUE"
        VARCHAR role "ENUM(SUPER_ADMIN, DEPT_OFFICER)"
        INT dept_id FK "NULL only for SUPER_ADMIN, REFERENCES departments"
        TINYINT is_active "Default 1"
        DATETIME created_at "Default CURRENT_TIMESTAMP"
    }

    CITIZENS {
        INT id PK "AUTO_INCREMENT"
        CHAR cnic UK "CHAR(13), 13-digit CHECK, UNIQUE"
        VARCHAR first_name "VARCHAR(50), NOT NULL"
        VARCHAR last_name "VARCHAR(50), NOT NULL"
        VARCHAR gender "ENUM(Male, Female, Other)"
        DATE date_of_birth "NULL"
        VARCHAR email UK "VARCHAR(100), NOT NULL, UNIQUE"
        VARCHAR phone "VARCHAR(20), NULL"
        VARCHAR address "VARCHAR(255), NULL"
        INT city_id FK "NULL, REFERENCES cities"
        CHAR password_hash "CHAR(64), SHA-256(salt + password)"
        CHAR salt "CHAR(32)"
        TINYINT is_active "Soft delete: 1 active, 0 inactive"
        DATETIME registered_date "Default CURRENT_TIMESTAMP"
    }

    COMPLAINTS {
        INT id PK "AUTO_INCREMENT"
        VARCHAR tracking_id UK "VARCHAR(20), CMP-YYYY-NNNNNN, UNIQUE"
        INT citizen_id FK "NOT NULL, REFERENCES citizens"
        INT category_id FK "NOT NULL, REFERENCES categories"
        VARCHAR subject "VARCHAR(150), NOT NULL"
        TEXT description "NOT NULL"
        VARCHAR status "ENUM(Pending, In Progress, Resolved, Rejected)"
        INT assigned_admin_id FK "NULL, REFERENCES admins"
        TEXT admin_remarks "NULL, latest remarks"
        DATETIME submitted_at "Default CURRENT_TIMESTAMP"
        DATETIME updated_at "ON UPDATE CURRENT_TIMESTAMP"
        DATETIME resolved_at "Set/cleared by trigger"
    }

    COMPLAINT_STATUS_HISTORY {
        INT history_id PK "AUTO_INCREMENT"
        INT complaint_id FK "NOT NULL, REFERENCES complaints"
        VARCHAR old_status "NULL only on the first row"
        VARCHAR new_status "NOT NULL"
        INT changed_by_admin_id FK "NULL means citizen/system, REFERENCES admins"
        TEXT remarks "Snapshot of admin_remarks"
        DATETIME changed_at "Default CURRENT_TIMESTAMP"
    }

    NOTIFICATIONS {
        INT notification_id PK "AUTO_INCREMENT"
        INT citizen_id FK "NOT NULL, REFERENCES citizens"
        INT complaint_id FK "NULL for REGISTRATION, REFERENCES complaints"
        VARCHAR notification_type "ENUM(REGISTRATION, COMPLAINT_SUBMITTED, STATUS_CHANGED, RESOLVED, REJECTED)"
        VARCHAR title "VARCHAR(150), NOT NULL"
        TEXT message "NOT NULL"
        TINYINT is_read "Default 0"
        DATETIME created_at "Default CURRENT_TIMESTAMP"
    }

    COMPLAINT_ATTACHMENTS {
        INT attachment_id PK "AUTO_INCREMENT"
        INT complaint_id FK "NOT NULL, REFERENCES complaints"
        VARCHAR file_name "VARCHAR(255), original filename"
        VARCHAR file_path UK "VARCHAR(500), relative path inside uploads/, UNIQUE"
        VARCHAR file_type "ENUM(IMAGE, VIDEO)"
        BIGINT file_size "CHECK (file_size > 0)"
        DATETIME uploaded_at "Default CURRENT_TIMESTAMP"
    }
```

| Table | Purpose |
|---|---|
| `provinces` / `cities` | Normalized location lookup; a city belongs to one province |
| `departments` | Government departments that resolve complaints |
| `categories` | Complaint categories; each belongs to one department |
| `admins` | Super admins and department officers with salted password hashes |
| `citizens` | Registered citizens; `is_active` implements soft delete |
| `complaints` | Complaint record, status, assignment, remarks, timestamps |
| `complaint_status_history` | Append-only audit trail of status changes |
| `notifications` | Permanent in-app notifications per citizen |
| `complaint_attachments` | Metadata and relative paths for local media |

Key design points:

- Department is derived through `categories.dept_id`; it is not stored on
  `complaints` (3NF).
- `cities` stores `province_id` instead of repeating province names.
- Foreign keys use `ON DELETE RESTRICT`; government records are not cascade
  deleted.
- Citizens are deactivated with `is_active`, not physically deleted.
- Unique keys cover CNIC, email, username, tracking ID, and attachment path.
- `complaint_attachments` stores metadata only; media bytes stay on disk.

The current schema has **10 tables**: 8 created by `database_setup.sql` and 2
additive migration tables.

## Database implementation

**Triggers (5)**

| Trigger | Behavior |
|---|---|
| `trg_complaint_after_insert` | Writes the first history row when a complaint is inserted |
| `trg_complaint_before_update` | Sets `resolved_at` when entering Resolved; clears it when leaving |
| `trg_complaint_after_update` | Writes a history row when the status changes, using `@current_admin_id` |
| `trg_history_block_update` | Rejects any update to the audit log |
| `trg_history_block_delete` | Rejects any delete from the audit log |

**Views (2)**

- `vw_citizen_complaint_summary` — per-citizen totals and status counts using
  LEFT JOIN, GROUP BY, and conditional sums.
- `vw_complaint_details` — flattened complaint/citizen/category/department
  join with the optional assigned administrator.

**Transactions**

- Registration inserts the citizen and welcome notification atomically.
- Submission inserts the complaint, assigns the tracking ID, copies optional
  files, inserts attachment metadata and the notification, then commits.
- Status update locks the row with `SELECT ... FOR UPDATE`, checks department
  authorization, updates the row, verifies the trigger-written history row,
  inserts the notification, then commits.
- Email is sent only after commit.
- A pre-commit failure removes only files copied by that submission; a commit
  exception preserves files because the outcome is unknown.

## Testing status

The four major features were functionally tested by the project owner on the
current working copy.

| Area | Status |
|---|---|
| Compilation | `ant clean compile` succeeded: 35 source files, Java 11 target, JDK 26.0.1 toolchain |
| In-app notifications | Functionally tested |
| Email notifications | Functionally tested for the recorded events; registration welcome email tested with email enabled and disabled |
| Department-wise PDF reports | Functionally tested |
| Local image/MP4 attachments | Functionally tested |
| Automated tests | None |
| Exhaustive edge cases | Not individually documented |
| Java 11 runtime | Not separately verified |

This project does not claim exhaustive verification of every size limit,
corrupt-file case, rollback path, or authorization-bypass scenario. Some email
alert routes were also not individually exercised. See `AGENTS.md` and the
[PRD](docs/IDENTIX_PRD.pdf) (Markdown source: [`docs/IDENTIX_PRD.md`](docs/IDENTIX_PRD.md))
for the detailed testing record.

## Project structure

```text
IDENTIX/
├── build.xml                   Ant build file
├── manifest.mf                 Runtime manifest (main class + class path)
├── database_setup.sql          Fresh database schema, triggers, views, seed data
├── notifications.sql           Additive notifications table migration
├── complaint_attachments.sql   Additive attachment metadata migration
├── sample_data.sql             Optional demo citizens and complaints
├── report_queries.sql          Read-only reporting query examples
├── db.properties.example       Database configuration template
├── mail.properties.example     Email configuration template
├── assets/
│   ├── identix-hero.gif        Animated README banner
│   └── identix-hero.png        Static README banner / reduced-motion fallback
├── docs/
│   ├── IDENTIX_PRD.md          Product requirements and technical design (source)
│   ├── IDENTIX_PRD.pdf         Same document, formatted for submission (official)
│   └── diagrams/               Six Mermaid source diagrams
├── lib/                        Seven bundled JARs + licenses/
├── src/citizen/
│   ├── model/                  Data model classes
│   ├── dao/                    JDBC data access classes
│   ├── util/                   Database, email, PDF, attachment utilities
│   ├── resources/fonts/        DejaVu Sans regular/bold
│   └── ui/                     Swing screens
├── test/                       No automated test suite
├── uploads/                    Local attachment storage (runtime, git-ignored)
├── nbproject/                  NetBeans Ant project metadata
├── build/                      Generated build output (git-ignored)
└── dist/                       Generated distribution output (git-ignored)
```

The source tree contains 35 Java files.

## Documentation

- [`docs/IDENTIX_PRD.pdf`](docs/IDENTIX_PRD.pdf) — the same document as a
  formatted, print-ready PDF (37 pages; A4 narrative with A3 fold-out diagram
  plates and a single A2 entity-relationship plate). This PDF is the official
  deliverable for submission; the Markdown file below is the editable source.
- [`docs/IDENTIX_PRD.md`](docs/IDENTIX_PRD.md) — requirements, database design,
  Java implementation, verification, and diagram evidence checklist.
- [`docs/diagrams/`](docs/diagrams/) — editable Mermaid sources:
  ER diagram, system architecture, complaint lifecycle, submission sequence,
  status update sequence, and role-based access.

The Mermaid blocks in this README and in the PRD are generated from those
`.mmd` files and must stay synchronized. After any change to the PRD Markdown or
to a `.mmd` source, regenerate the PDF so the two versions cannot drift.

## Third-party libraries and licensing

| Component | Version | License |
|---|---|---|
| MySQL Connector/J | 9.3.0 | GPLv2 with the Universal FOSS Exception 1.0 |
| JavaMail (`javax.mail`) | 1.6.2 | CDDL 1.1 |
| Java Activation (`javax.activation`) | 1.2.0 | CDDL 1.1 |
| Apache PDFBox | 3.0.8 | Apache License 2.0 |
| Apache PDFBox IO | 3.0.8 | Apache License 2.0 |
| Apache FontBox | 3.0.8 | Apache License 2.0 (plus bundled third-party terms) |
| Apache Commons Logging | 1.4.0 | Apache License 2.0 |
| DejaVu Sans / DejaVu Sans Bold | bundled | Bitstream Vera / Arev terms; DejaVu changes public domain |

Full license and NOTICE texts are stored in `lib/licenses/`, with the mapping
documented in `lib/licenses/README.md`. This working copy does not declare a
project-level license.

## Known limitations and future scope

Current limitations:

- Desktop-only; no web or mobile client.
- Attachments and generated PDFs are local; there is no cloud sync.
- Citizens cannot reopen their own attachments after submission.
- A hard crash can leave an orphan `uploads/<tracking-id>/` folder.
- Email is best-effort with no durable retry queue.
- Notifications are not pushed; the unread badge refreshes every 30 seconds.
- PDF reports reject non-Latin scripts and have no date-range filters.
- Passwords use salted SHA-256, not bcrypt or Argon2.
- One shared JDBC connection; intended for one desktop user.
- The working directory must be the project root.
- MP4 playback depends on an operating-system player.
- Status values are validated, but no transition matrix is enforced.
- No automated tests; Java 11 runtime execution is unverified.
- No project-level license.

Future scope:

- Web version, last in the planned sequence.
- Citizen attachment viewing.
- Orphan attachment cleanup.
- Real-time notifications.
- Report date filters and summary totals.
- Stronger password hashing and automated tests.
