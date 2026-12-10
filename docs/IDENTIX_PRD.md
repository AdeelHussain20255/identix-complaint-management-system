# IDENTIX — Product Requirements and Technical Design

**Project:** IDENTIX — Relational Database Driven Citizen Complaint Management System  
**University:** Dawood University of Engineering & Technology  
**Department:** Computer Science  
**Course:** Database Systems (CS-2104), Third semester  
**Lecturer:** Engr. Poonam K.K

**Group Members:**
- Saim Arshad — 25F-CS-168 (Group Leader)
- Umayma Ahsan — 25F-CS-174
- Muhammad Anas — 25F-CS-183
- Mir M. Sarmad Ali — 25F-CS-149
- Muhammad Ibrahim — 25F-CS-138
- Adeel Hussain — 25F-CS-170

This document explains the implemented system. It is written for the project
group, the course instructor, and any developer who inherits the code. The
source tree, the SQL scripts, and the recorded functional tests are the
authority; the original presentation is treated as academic context only.

> **Testing note:** all four major features were functionally tested by the
> project owner. This document does not claim automated test coverage or
> exhaustive verification of every limit, corrupt file, rollback path, or
> authorization-bypass scenario.

---

## Contents

- [Part A — Product requirements](#part-a--product-requirements)
  - [A.1 Purpose and audience](#a1-purpose-and-audience)
  - [A.2 Project background](#a2-project-background)
  - [A.3 Problem statement](#a3-problem-statement)
  - [A.4 Objectives](#a4-objectives)
  - [A.5 Scope and exclusions](#a5-scope-and-exclusions)
  - [A.6 Stakeholders and user roles](#a6-stakeholders-and-user-roles)
  - [A.7 Functional requirements](#a7-functional-requirements)
  - [A.8 Non-functional requirements](#a8-non-functional-requirements)
  - [A.9 Citizen workflows](#a9-citizen-workflows)
  - [A.10 Administrator workflows](#a10-administrator-workflows)
  - [A.11 Complaint status model and business rules](#a11-complaint-status-model-and-business-rules)
  - [A.12 Assumptions and constraints](#a12-assumptions-and-constraints)
- [Part B — Database design and implementation](#part-b--database-design-and-implementation)
  - [B.1 Database overview](#b1-database-overview)
  - [B.2 Table inventory](#b2-table-inventory)
  - [B.3 Table specifications](#b3-table-specifications)
  - [B.4 Relationships and cardinalities](#b4-relationships-and-cardinalities)
  - [B.5 Keys and referential integrity](#b5-keys-and-referential-integrity)
  - [B.6 Indexes](#b6-indexes)
  - [B.7 Normalization and functional dependencies](#b7-normalization-and-functional-dependencies)
  - [B.8 Triggers](#b8-triggers)
  - [B.9 Views](#b9-views)
  - [B.10 Transactions and ACID](#b10-transactions-and-acid)
  - [B.11 Audit trail and append-only protection](#b11-audit-trail-and-append-only-protection)
  - [B.12 Department and category mapping](#b12-department-and-category-mapping)
  - [B.13 Attachment metadata and file storage](#b13-attachment-metadata-and-file-storage)
  - [B.14 Report query explanations](#b14-report-query-explanations)
  - [B.15 Data integrity summary](#b15-data-integrity-summary)
- [Part C — Java application implementation](#part-c--java-application-implementation)
  - [C.1 Architecture and layers](#c1-architecture-and-layers)
  - [C.2 Package structure](#c2-package-structure)
  - [C.3 Swing UI and event handling](#c3-swing-ui-and-event-handling)
  - [C.4 Model classes](#c4-model-classes)
  - [C.5 DAO pattern](#c5-dao-pattern)
  - [C.6 JDBC and PreparedStatement](#c6-jdbc-and-preparedstatement)
  - [C.7 Connection management](#c7-connection-management)
  - [C.8 Transaction handling](#c8-transaction-handling)
  - [C.9 Authentication](#c9-authentication)
  - [C.10 Authorization](#c10-authorization)
  - [C.11 Notifications](#c11-notifications)
  - [C.12 Email service](#c12-email-service)
  - [C.13 PDF generation](#c13-pdf-generation)
  - [C.14 Attachment service and file handling](#c14-attachment-service-and-file-handling)
  - [C.15 Java-to-database integration examples](#c15-java-to-database-integration-examples)
  - [C.16 Error handling and user feedback](#c16-error-handling-and-user-feedback)
- [Part D — Verification, limitations and future scope](#part-d--verification-limitations-and-future-scope)
  - [D.1 Testing approach](#d1-testing-approach)
  - [D.2 Confirmed results](#d2-confirmed-results)
  - [D.3 Not verified](#d3-not-verified)
  - [D.4 Database safety](#d4-database-safety)
  - [D.5 Known limitations](#d5-known-limitations)
  - [D.6 Deferred features](#d6-deferred-features)
  - [D.7 Future improvements](#d7-future-improvements)
  - [D.8 Diagram-to-source evidence checklist](#d8-diagram-to-source-evidence-checklist)

---

# Part A — Product requirements

## A.1 Purpose and audience

This document has two purposes:

1. Define what IDENTIX is required to do and for whom.
2. Explain how the current Java and MySQL implementation satisfies those
   requirements, with enough detail to defend the design in a viva.

It is not a line-by-line source manual. It focuses on the database design, the
Java layers that use that database, and the evidence behind each technical
claim.

## A.2 Project background

---

IDENTIX is a desktop Citizen Complaint Management System built as a
third-semester Database Systems project. Citizens register, submit complaints
with optional photo or video evidence, and follow their resolution.
Administrators work through a department-scoped complaint queue, record
remarks and status changes, review attachments, and generate department-wise
PDF reports.

The system is a Java Swing client that talks to MySQL 8 through plain JDBC. It
is an Ant/NetBeans project and runs on one local machine. It is deliberately
not a web or cloud application.

**Academic attribution**

- University: Dawood University of Engineering & Technology.
- Department: Computer Science.
- Course: Database Systems (CS-2104), third semester.
- Lecturer: Engr. Poonam K.K.
- Group members: Saim Arshad (25F-CS-168, Group Leader), Umayma Ahsan
  (25F-CS-174), Muhammad Anas (25F-CS-183), Mir M. Sarmad Ali (25F-CS-149),
  Muhammad Ibrahim (25F-CS-138), and Adeel Hussain (25F-CS-170).

## A.3 Problem statement

---

Manual complaint handling creates four recurring problems:

- **Lost or duplicated complaints** when requests arrive through paper,
  phone calls, or informal messages.
- **No reliable audit trail** showing who changed a complaint, when, and why.
- **No clear ownership** because complaints are not tied to a responsible
  department through a controlled category list.
- **Weak citizen feedback** because status changes and remarks are not
  communicated back consistently.

A relational database with enforced keys, constrained status values, and an
append-only history table addresses these problems directly.

## A.4 Objectives

---

1. Model citizens, departments, categories, complaints, attachments,
   notifications, and audit history as normalized relational tables.
2. Enforce data integrity with primary keys, foreign keys, unique keys,
   `CHECK` constraints, and `ENUM` status values.
3. Provide separate citizen and administrator experiences with salted password
   authentication.
4. Route every complaint to a department through its category, and restrict
   department officers to their own department.
5. Record every status change in an immutable history table.
6. Support optional JPG/JPEG/PNG and MP4 evidence without storing media inside
   MySQL.
7. Notify citizens in-app and by email, and alert the responsible
   administrators about new complaints.
8. Generate department-wise PDF reports from the same relational data.

## A.5 Scope and exclusions

---

**In scope**

- Desktop Java Swing application.
- MySQL 8 schema, triggers, views, and seed data.
- Citizen self-registration and administrator-created citizen accounts.
- Complaint submission, tracking, status history, notifications, and email.
- Local attachment storage with metadata in MySQL.
- Department-scoped PDF reports.

**Out of scope**

- Web or mobile clients.
- Cloud file storage or third-party file services.
- Payment, billing, or GIS features.
- Real-time push notifications.
- Automated test suites.
- A project-level open-source license.

## A.6 Stakeholders and user roles

---

| Role | How they authenticate | What they can do |
|---|---|---|
| Citizen | Email address + password; account must be active | Register, manage profile, submit complaints, track own complaints, read own notifications |
| Super Admin (`SUPER_ADMIN`) | Username + password; account must be active | View all citizens and all complaints, update any complaint, review attachments, generate reports for any department |
| Department Officer (`DEPT_OFFICER`) | Username + password; account must be active and linked to a department | View and update only complaints in their department, review those attachments, generate their department's report |
| Email recipient | Not an application role | Receives citizen confirmation/status email or an administrator new-complaint alert |

The database also stores `changed_by_admin_id = NULL` history rows to represent
system or citizen actions such as the initial submission.

## A.7 Functional requirements

---

| ID | Requirement |
|---|---|
| FR-01 | A citizen can self-register with a unique 13-digit CNIC, unique email, and password. |
| FR-02 | The system stores only a salted SHA-256 hash of each password. |
| FR-03 | A citizen can log in with email and password; inactive accounts are rejected. |
| FR-04 | A citizen can view and update profile fields and change the password. |
| FR-05 | A citizen can submit a complaint with category, subject, and description. |
| FR-06 | A complaint receives a unique tracking ID in the form `CMP-YYYY-NNNNNN`. |
| FR-07 | A citizen can attach up to five JPG/JPEG/PNG or MP4 files within the size limits. |
| FR-08 | A citizen can list and track only their own complaints. |
| FR-09 | A citizen can read, mark read, and mark all read their own notifications. |
| FR-10 | A citizen receives email for complaint submission, status changes, and registration welcome. |
| FR-11 | An administrator can list, search, add, edit, and deactivate citizens. |
| FR-12 | A Super Admin sees all complaints; an officer sees only their department. |
| FR-13 | An administrator can change status and record remarks. |
| FR-14 | Every status change is recorded in an append-only history table. |
| FR-15 | An administrator can list and open complaint attachments. |
| FR-16 | Images preview inside the application; MP4 opens in the system player. |
| FR-17 | A Super Admin can generate a PDF for any department; an officer only for their own. |
| FR-18 | New complaints trigger email alerts to active super admins and the responsible active officer(s). |
| FR-19 | The system displays department and status statistics. |
| FR-20 | All citizen data access is scoped to the logged-in citizen. |

## A.8 Non-functional requirements

---

| Area | Requirement and current implementation |
|---|---|
| Data integrity | Foreign keys, unique keys, `CHECK` constraints, and `ENUM` values are enforced by MySQL. |
| Auditability | `complaint_status_history` is append-only; triggers block `UPDATE` and `DELETE`. |
| Security | Salted SHA-256 hashing; no plaintext passwords; scoped queries; path checks for attachments. |
| Usability | Swing forms with validation messages, status colours, tables, and dialogs. |
| Reliability | Registration, submission, and status updates are transactional. |
| Portability | Java 11 bytecode, JDBC, and bundled JARs; no installer-specific APIs. |
| Performance | Suitable for single-user desktop use; no connection pool or pagination. |
| Maintainability | Layered packages, DAO separation, central theme, and documented SQL scripts. |
| Privacy | Attachments and generated PDFs stay on the local machine; email is optional. |

## A.9 Citizen workflows

---

1. **Register** — enter CNIC, name, gender, date of birth, email, phone,
   address, city, and password. The UI checks the 13-digit CNIC and password
   confirmation; MySQL re-checks the CNIC pattern and unique email/CNIC.
2. **Log in** — email + password; inactive accounts are rejected.
3. **Manage profile** — view details, edit allowed fields, change password
   (new salt and hash are generated).
4. **Submit complaint** — choose a category (which implies a department), enter
   subject and description, optionally attach media, submit.
5. **Track** — enter a tracking ID; the UI shows the complaint only if it
   belongs to the logged-in citizen.
6. **Notifications** — open the inbox, read messages, mark one or all read.
7. **Email** — optional confirmation and status messages.

## A.10 Administrator workflows

---

1. **Log in** with username + password.
2. **Citizens** — list, search, add, edit, deactivate.
3. **Complaints** — filter by status; the list is department-scoped for
   officers.
4. **View detail** — description, assignment, remarks, status history, and
   attachments.
5. **Update status** — choose In Progress, Resolved, or Rejected; enter remarks.
6. **Statistics** — citizen counts, gender split, province/city distribution,
   complaints per department.
7. **Reports** — choose an allowed department, query rows, confirm the save
   path, generate the PDF in a background worker.

## A.11 Complaint status model and business rules

---

The database defines `status` as
`ENUM('Pending','In Progress','Resolved','Rejected')`.

The Java DAO validates that a requested status is one of those four strings.
It does **not** enforce a restrictive transition matrix, and the administrator
UI keeps the In Progress, Resolved, and Rejected buttons enabled regardless of
the current status. Pending is normally assigned only at submission, but the
DAO would accept a direct call with `Pending` as well. The lifecycle diagram
therefore shows reachable administrator actions rather than an invented
workflow.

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

Rules that are enforced:

- A status change writes exactly one history row because of
  `trg_complaint_after_update`.
- A remark-only update keeps the same status and writes no history row.
- Entering Resolved sets `resolved_at`; leaving Resolved clears it.
- A real status change inserts one notification:
  `RESOLVED`, `REJECTED`, or `STATUS_CHANGED`.
- A real status change sends one post-commit email.
- `assigned_admin_id` is set to the administrator performing the update.
- Department officers may update only complaints whose category belongs to
  their department; the check happens after the row is locked.

## A.12 Assumptions and constraints

---

- The application runs from the project folder so `db.properties`,
  `mail.properties`, and `uploads/` resolve correctly.
- One shared JDBC connection serves the whole desktop application.
- Email is optional and best-effort; the application works without it.
- MySQL 8.0.16 or newer is required for enforced `CHECK` constraints.
- The build was verified with JDK 26.0.1 targeting Java 11; a Java 11 runtime
  has not been separately verified.
- The presentation's older technical claims are not used where they conflict
  with the current source.

---

# Part B — Database design and implementation

## B.1 Database overview

| Property | Value |
|---|---|
| DBMS | MySQL 8 |
| Database | `citizen_management` |
| Storage engine | InnoDB |
| Character set | `utf8mb4` / `utf8mb4_unicode_ci` |
| Current tables | 10 |
| Triggers | 5 |
| Views | 2 |
| Access layer | Plain JDBC from Java 11 |

The schema is split across three scripts:

- `database_setup.sql` — creates the database, 8 tables, 5 triggers, 2 views,
  lookup/seed data, and 4 administrator accounts.
- `notifications.sql` — additive migration for the `notifications` table.
- `complaint_attachments.sql` — additive migration for
  `complaint_attachments`.

`database_setup.sql` issues `CREATE DATABASE` but contains **no `DROP`
statement**, despite its outdated header comment. It fails if
`citizen_management` already exists.

## B.2 Table inventory

---

| # | Table | Created by | Role |
|---|---|---|---|
| 1 | `provinces` | `database_setup.sql` | Province lookup |
| 2 | `cities` | `database_setup.sql` | City lookup; belongs to a province |
| 3 | `departments` | `database_setup.sql` | Departments that resolve complaints |
| 4 | `categories` | `database_setup.sql` | Complaint categories; each owns one department |
| 5 | `admins` | `database_setup.sql` | Super admins and department officers |
| 6 | `citizens` | `database_setup.sql` | Registered citizens |
| 7 | `complaints` | `database_setup.sql` | Complaint records |
| 8 | `complaint_status_history` | `database_setup.sql` | Append-only status audit log |
| 9 | `notifications` | `notifications.sql` | Permanent citizen notification inbox |
| 10 | `complaint_attachments` | `complaint_attachments.sql` | Metadata for local media files |

Seed data created by `database_setup.sql`:

- 7 provinces
- 28 cities
- 6 departments
- 15 categories
- 4 administrators

`sample_data.sql` optionally adds 4 citizens and 8 complaints, then performs
status updates that exercise the triggers.

## B.3 Table specifications

---

### B.3.1 `provinces`

| Column | Type | Notes |
|---|---|---|
| `province_id` | `INT UNSIGNED` | Primary key, auto-increment |
| `name` | `VARCHAR(50)` | Not null, unique |

Purpose: normalized province lookup. Keeping province names here avoids
repeating a province string on every city or citizen row.

### B.3.2 `cities`

| Column | Type | Notes |
|---|---|---|
| `city_id` | `INT` | Primary key, auto-increment |
| `name` | `VARCHAR(60)` | Not null |
| `province_id` | `INT UNSIGNED` | Not null, FK → `provinces.province_id`, `ON DELETE RESTRICT` |

Additional constraint: `UNIQUE (name, province_id)`. A city name can repeat in
different provinces, but not inside the same province.

### B.3.3 `departments`

---

| Column | Type | Notes |
|---|---|---|
| `dept_id` | `INT` | Primary key, auto-increment |
| `name` | `VARCHAR(80)` | Not null, unique |
| `description` | `VARCHAR(255)` | Nullable |
| `contact_email` | `VARCHAR(100)` | Nullable; informational only |

`contact_email` is **not** used for new-complaint alerts. Alerts use
`admins.email`.

### B.3.4 `categories`

---

| Column | Type | Notes |
|---|---|---|
| `category_id` | `INT` | Primary key, auto-increment |
| `name` | `VARCHAR(80)` | Not null, unique |
| `dept_id` | `INT` | Not null, FK → `departments.dept_id`, `ON DELETE RESTRICT` |

Each category belongs to exactly one department. This is the bridge that lets
the system derive a complaint's department without storing `dept_id` on
`complaints`.

### B.3.5 `admins`

---

| Column | Type | Notes |
|---|---|---|
| `id` | `INT` | Primary key, auto-increment |
| `username` | `VARCHAR(50)` | Not null, unique |
| `password_hash` | `CHAR(64)` | SHA-256(salt + password), hex |
| `salt` | `CHAR(32)` | 32 hex characters |
| `full_name` | `VARCHAR(100)` | Not null |
| `email` | `VARCHAR(100)` | Not null, unique |
| `role` | `ENUM('SUPER_ADMIN','DEPT_OFFICER')` | Default `DEPT_OFFICER` |
| `dept_id` | `INT` | Nullable, FK → `departments.dept_id` |
| `is_active` | `TINYINT(1)` | Default 1 |
| `created_at` | `DATETIME` | Default `CURRENT_TIMESTAMP` |

Table-level `CHECK`:

```sql
CHECK (role = 'SUPER_ADMIN' OR dept_id IS NOT NULL)
```

This allows a super admin with no department and requires every department
officer to belong to one. The `dept_id` foreign key has no explicit
`ON DELETE`/`ON UPDATE` clause, so MySQL applies its default `RESTRICT`
behaviour.

### B.3.6 `citizens`

---

| Column | Type | Notes |
|---|---|---|
| `id` | `INT` | Primary key, auto-increment |
| `cnic` | `CHAR(13)` | Not null, unique, `CHECK` matches `^[0-9]{13}$` |
| `first_name` | `VARCHAR(50)` | Not null |
| `last_name` | `VARCHAR(50)` | Not null |
| `gender` | `ENUM('Male','Female','Other')` | Not null |
| `date_of_birth` | `DATE` | Nullable |
| `email` | `VARCHAR(100)` | Not null, unique |
| `phone` | `VARCHAR(20)` | Nullable |
| `address` | `VARCHAR(255)` | Nullable |
| `city_id` | `INT` | Nullable, FK → `cities.city_id`, `ON UPDATE CASCADE` only |
| `password_hash` | `CHAR(64)` | SHA-256(salt + password) |
| `salt` | `CHAR(32)` | 32 hex characters |
| `is_active` | `TINYINT(1)` | Soft-delete flag, default 1 |
| `registered_date` | `DATETIME` | Default `CURRENT_TIMESTAMP` |

Indexes: `idx_citizens_name(last_name, first_name)` and
`idx_citizens_city(city_id)`.

### B.3.7 `complaints`

---

| Column | Type | Notes |
|---|---|---|
| `id` | `INT` | Primary key, auto-increment |
| `tracking_id` | `VARCHAR(20)` | Not null, unique, `CMP-YYYY-NNNNNN` |
| `citizen_id` | `INT` | Not null, FK → `citizens.id` |
| `category_id` | `INT` | Not null, FK → `categories.category_id` |
| `subject` | `VARCHAR(150)` | Not null |
| `description` | `TEXT` | Not null |
| `status` | `ENUM('Pending','In Progress','Resolved','Rejected')` | Default `Pending` |
| `assigned_admin_id` | `INT` | Nullable, FK → `admins.id` |
| `admin_remarks` | `TEXT` | Nullable |
| `submitted_at` | `DATETIME` | Default `CURRENT_TIMESTAMP` |
| `updated_at` | `DATETIME` | Default and `ON UPDATE CURRENT_TIMESTAMP` |
| `resolved_at` | `DATETIME` | Nullable; maintained by trigger |

All three foreign keys use `ON DELETE RESTRICT ON UPDATE CASCADE`.

Indexes: `idx_complaints_citizen`, `idx_complaints_cat_stat(category_id,
status)`, `idx_complaints_status`, `idx_complaints_submitted`.

### B.3.8 `complaint_status_history`

---

| Column | Type | Notes |
|---|---|---|
| `history_id` | `INT` | Primary key, auto-increment |
| `complaint_id` | `INT` | Not null, FK → `complaints.id` |
| `old_status` | `VARCHAR(20)` | Nullable only on the first row |
| `new_status` | `VARCHAR(20)` | Not null |
| `changed_by_admin_id` | `INT` | Nullable, FK → `admins.id`; NULL means citizen/system |
| `remarks` | `TEXT` | Snapshot of the remarks at change time |
| `changed_at` | `DATETIME` | Default `CURRENT_TIMESTAMP` |

Index: `idx_hist_complaint(complaint_id, changed_at)`. Foreign keys use
`ON DELETE RESTRICT ON UPDATE CASCADE`.

### B.3.9 `notifications`

---

| Column | Type | Notes |
|---|---|---|
| `notification_id` | `INT` | Primary key, auto-increment |
| `citizen_id` | `INT` | Not null, FK → `citizens.id` |
| `complaint_id` | `INT` | Nullable, FK → `complaints.id`; NULL for registration |
| `notification_type` | `ENUM('REGISTRATION','COMPLAINT_SUBMITTED','STATUS_CHANGED','RESOLVED','REJECTED')` | Not null |
| `title` | `VARCHAR(150)` | Not null |
| `message` | `TEXT` | Not null |
| `is_read` | `TINYINT(1)` | Default 0 |
| `created_at` | `DATETIME` | Default `CURRENT_TIMESTAMP` |

Indexes: `idx_notif_citizen(citizen_id, is_read, created_at)` and
`idx_notif_complaint(complaint_id)`. Both foreign keys use
`ON DELETE RESTRICT ON UPDATE CASCADE`, so notifications are never
automatically deleted.

### B.3.10 `complaint_attachments`

---

| Column | Type | Notes |
|---|---|---|
| `attachment_id` | `INT` | Primary key, auto-increment |
| `complaint_id` | `INT` | Not null, FK → `complaints.id` |
| `file_name` | `VARCHAR(255)` | Original filename shown to users |
| `file_path` | `VARCHAR(500)` | Unique relative path, e.g. `uploads/CMP-2026-000021/attachment_01.jpg` |
| `file_type` | `ENUM('IMAGE','VIDEO')` | Not null |
| `file_size` | `BIGINT` | Bytes, `CHECK (file_size > 0)` |
| `uploaded_at` | `DATETIME` | Default `CURRENT_TIMESTAMP` |

Index: `idx_attachment_complaint(complaint_id)`. The FK uses
`ON DELETE RESTRICT ON UPDATE CASCADE`. No binary media is stored in MySQL.

## B.4 Relationships and cardinalities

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

Reading the notation:

- `||--o{` means one side is mandatory and the other side has zero or many
  rows.
- `|o--o{` means the left side is optional for each right-side row.
- `||--|{` on complaints → history reflects the initial history row written by
  the insert trigger: every complaint has at least one history row.

Relationship summary:

| Parent | Child | Cardinality | Optional side |
|---|---|---|---|
| `provinces` | `cities` | 1 : N | City must have a province |
| `cities` | `citizens` | 1 : N | Citizen may have no city |
| `departments` | `categories` | 1 : N | Category must have a department |
| `departments` | `admins` | 1 : N | Super admin may have no department |
| `citizens` | `complaints` | 1 : N | Citizen may have no complaints |
| `categories` | `complaints` | 1 : N | Complaint must have a category |
| `admins` | `complaints` | 1 : N | Assignment is optional |
| `complaints` | `complaint_status_history` | 1 : N | At least one row via trigger |
| `admins` | `complaint_status_history` | 1 : N | `changed_by_admin_id` may be NULL |
| `citizens` | `notifications` | 1 : N | Citizen may have no notifications |
| `complaints` | `notifications` | 1 : N | `complaint_id` may be NULL |
| `complaints` | `complaint_attachments` | 1 : N | Attachments are optional |

There is no one-to-one relationship and no many-to-many junction table.

## B.5 Keys and referential integrity

**Primary keys** are surrogate `INT AUTO_INCREMENT` columns in every table.

**Alternate/candidate keys** prevent duplicate business data:

- `provinces.name`
- `cities(name, province_id)`
- `departments.name`
- `categories.name`
- `admins.username`, `admins.email`
- `citizens.cnic`, `citizens.email`
- `complaints.tracking_id`
- `complaint_attachments.file_path`

**Referential actions**

- Most foreign keys use `ON DELETE RESTRICT`: government records cannot be
  deleted while referenced.
- `ON UPDATE CASCADE` is used on complaint, history, notification, and
  attachment foreign keys.
- `citizens.city_id` uses only `ON UPDATE CASCADE`; deleting a referenced city
  is restricted by the default action.
- `admins.dept_id` has no explicit action, so both delete and update default to
  `RESTRICT`.

## B.6 Indexes

| Index | Table | Columns | Why |
|---|---|---|---|
| `idx_citizens_name` | `citizens` | `(last_name, first_name)` | Name search |
| `idx_citizens_city` | `citizens` | `(city_id)` | City statistics and joins |
| `idx_complaints_citizen` | `complaints` | `(citizen_id)` | Citizen complaint list |
| `idx_complaints_cat_stat` | `complaints` | `(category_id, status)` | Category/status filtering |
| `idx_complaints_status` | `complaints` | `(status)` | Status filter on admin queue |
| `idx_complaints_submitted` | `complaints` | `(submitted_at)` | Newest-first ordering |
| `idx_hist_complaint` | history | `(complaint_id, changed_at)` | Per-complaint audit trail |
| `idx_notif_citizen` | `notifications` | `(citizen_id, is_read, created_at)` | Inbox and unread count |
| `idx_notif_complaint` | `notifications` | `(complaint_id)` | Complaint-related notifications |
| `idx_attachment_complaint` | attachments | `(complaint_id)` | Attachment list for a complaint |

Unique keys and foreign keys also create indexes automatically.

## B.7 Normalization and functional dependencies

### First normal form (1NF)

Every column stores one atomic value. There are no repeating groups such as
`attachment_1`, `attachment_2`, or `phone_1`, `phone_2`. Attachments are moved
to their own table, and status changes are moved to a history table.

### Second normal form (2NF)

Every table uses a single-column surrogate primary key, so no non-key column
depends on only part of a composite key. `cities` also has the candidate key
`(name, province_id)`; its non-key attributes do not depend on only part of
that key.

### Third normal form (3NF)

IDENTIX removes transitive dependencies in three visible places:

1. **City and province.** `citizens.city_id` references `cities`, and
   `cities.province_id` references `provinces`. The citizen table does not
   store a province string, so `citizen → city → province` is not duplicated.
2. **Complaint and department.** `complaints.category_id` references
   `categories`, and `categories.dept_id` references `departments`. The
   complaint table does not store `department_name` or `dept_id`, avoiding the
   transitive dependency `complaint → category → department`.
3. **Admin and department.** `admins` stores `dept_id`, not a department name.

The derived department is reconstructed with joins and exposed through
`vw_complaint_details`.

**Functional dependency examples**

- `citizen_id → first_name, last_name, cnic, email, ...`
- `cnic → citizen_id` and `email → citizen_id` (candidate keys)
- `category_id → name, dept_id`
- `dept_id → name, description, contact_email`
- `complaint_id → tracking_id, citizen_id, category_id, status, ...`
- `tracking_id → complaint_id` (alternate key)
- `history_id → complaint_id, old_status, new_status, changed_by_admin_id, ...`
- `attachment_id → complaint_id, file_name, file_path, file_type, file_size`
- `file_path → attachment_id` (unique alternate key)
- `(name, province_id) → city_id` in `cities`
- `username → id` and `email → id` in `admins`

`tracking_id` is derived from the generated complaint id plus the year, but it
is stored because it is the stable identifier citizens use. It is an alternate
key, not a duplicated descriptive attribute.

## B.8 Triggers

### T1 — `trg_complaint_after_insert`

Runs after each complaint insert. Writes the first history row with
`old_status = NULL`, `new_status = NEW.status`, `changed_by_admin_id = NULL`,
and remarks `'Complaint submitted'`.

### T2 — `trg_complaint_before_update`

Runs before each complaint update:

- If the new status is `Resolved` and the old status was not, sets
  `resolved_at = NOW()`.
- If the new status is not `Resolved`, clears `resolved_at`.

### T3 — `trg_complaint_after_update`

Runs after each complaint update. When `OLD.status <> NEW.status`, inserts a
history row using:

- `complaint_id = NEW.id`
- `old_status = OLD.status`
- `new_status = NEW.status`
- `changed_by_admin_id = @current_admin_id`
- `remarks = NEW.admin_remarks`

`@current_admin_id` is a MySQL session variable set by `ComplaintDAO` on the
same connection before the update and cleared in a `finally` block.

### T4 — `trg_history_block_update`

Raises SQLSTATE `45000` on any update to `complaint_status_history`.

### T5 — `trg_history_block_delete`

Raises SQLSTATE `45000` on any delete from `complaint_status_history`.

Together, T4 and T5 make the audit log append-only at the database level, not
only in the Java code.

## B.9 Views

### `vw_citizen_complaint_summary`

```sql
SELECT ci.id AS citizen_id,
       ci.cnic,
       CONCAT(ci.first_name, ' ', ci.last_name) AS citizen_name,
       COUNT(c.id) AS total_complaints,
       COALESCE(SUM(c.status = 'Pending'), 0) AS pending,
       COALESCE(SUM(c.status = 'In Progress'), 0) AS in_progress,
       COALESCE(SUM(c.status = 'Resolved'), 0) AS resolved,
       COALESCE(SUM(c.status = 'Rejected'), 0) AS rejected,
       MAX(c.submitted_at) AS last_complaint_at
FROM citizens ci
LEFT JOIN complaints c ON c.citizen_id = ci.id
GROUP BY ci.id, ci.cnic, ci.first_name, ci.last_name;
```

Teaching points:

- `LEFT JOIN` keeps citizens who have never complained.
- MySQL evaluates `c.status = 'Pending'` as 1 or 0, and `SUM` counts matches.
- `COALESCE` converts `NULL` sums to 0.
- This is an aggregate **view**: the counts are computed when the view is
  queried, not stored as duplicated columns.

### `vw_complaint_details`

Joins `complaints`, `citizens`, `categories`, and `departments`, then
`LEFT JOIN`s `admins` for the optional assignee. It flattens the normalized
schema into the display shape used by `ComplaintDAO` and `ReportDAO`.

This view is a read-only convenience. The underlying normalized tables remain
the source of truth.

## B.10 Transactions and ACID

### Registration

`CitizenDAO.addCitizen`:

1. Disables auto-commit.
2. Resolves the city, inserting a province/city if necessary.
3. Inserts the citizen with `RETURN_GENERATED_KEYS`.
4. Inserts a `REGISTRATION` notification on the same connection.
5. Commits, or rolls back on failure, then restores auto-commit.

### Complaint submission

```mermaid
%% IDENTIX complaint submission transaction.
%% Evidence: ComplaintDAO.submitComplaint(Complaint, List<File>) lines 49-147,
%% AttachmentService.copyIntoComplaintFolder lines 144-209,
%% AttachmentDAO.insertBatch lines 28-46, NotificationDAO.insert lines 29-44,
%% AdminDAO.getAlertRecipients lines 47-52, EmailService lines 86-189.
sequenceDiagram
    autonumber
    actor Citizen
    participant UI as CitizenDashboardFrame
    participant DAO as ComplaintDAO
    participant ATT as AttachmentService and AttachmentDAO
    participant DB as MySQL
    participant N as NotificationDAO
    participant M as EmailService

    Citizen->>UI: Complete form and choose optional attachments
    UI->>UI: Validate fields and AttachmentService.validateSelection()
    UI->>DAO: submitComplaint(complaint, files)

    DAO->>DB: setAutoCommit(false)
    DAO->>DB: INSERT complaints with TMP-UUID tracking_id and 'Pending'
    DB-->>DAO: generated id via RETURN_GENERATED_KEYS
    DAO->>DB: UPDATE complaints SET tracking_id = CMP-YYYY-NNNNNN
    Note over DAO,DB: The AFTER INSERT trigger writes the first history row.

    alt files were selected
        DAO->>ATT: copyIntoComplaintFolder(files, trackingId)
        ATT->>ATT: Re-validate limits and create a new uploads/tracking-id folder
        ATT-->>DAO: attachment metadata rows
        DAO->>ATT: AttachmentDAO.insertBatch(connection, id, rows)
        ATT->>DB: INSERT complaint_attachments on the same connection
    end

    DAO->>N: insert COMPLAINT_SUBMITTED notification
    N->>DB: INSERT notifications on the same connection
    DAO->>DB: Read citizen, category, department and alert recipients
    Note over DAO,DB: Email context is read before commit so the shared<br/>connection is never used by the mail worker.

    DAO->>DB: commit()
    alt commit succeeded
        DAO->>M: sendSubmissionConfirmation and admin alerts
        M-->>Citizen: Email after commit, asynchronous and best-effort
        DAO-->>UI: tracking ID
        UI->>UI: Show tracking ID and refresh notification badge
    else failure before commit was attempted
        DAO->>DB: rollback()
        DAO->>ATT: delete only files copied by this submission
        DAO-->>UI: SQLException
    else commit() itself threw
        DAO->>DB: attempt rollback
        Note over DAO,ATT: Copied files are preserved because the<br/>commit outcome is unknown.
        DAO-->>UI: original exception
    end

    DAO->>DB: finally: restore the previous autoCommit value
```

ACID interpretation:

- **Atomicity** — complaint, tracking ID, optional files/metadata, and
  notification either all commit or all roll back.
- **Consistency** — foreign keys, `ENUM`, and `CHECK` constraints must hold.
- **Isolation** — a single shared connection and a single desktop user; the
  generated key supplies the unique tracking ID.
- **Durability** — once committed, InnoDB persists the rows. History rows are
  append-only.

If `commit()` itself throws, the outcome is unknown. The DAO attempts a
rollback but **keeps** the copied files, because deleting them could break a
row that actually committed. A pre-commit failure removes only the files copied
by that submission and removes the folder only if it is empty.

### Status update

```mermaid
%% IDENTIX status update and audit workflow.
%% Evidence: ComplaintDAO.updateStatus lines 210-307,
%% AdminComplaintsPanel.updateStatus lines 441-455,
%% database_setup.sql triggers trg_complaint_before_update,
%% trg_complaint_after_update, trg_history_block_update,
%% trg_history_block_delete, and NotificationDAO.insert.
sequenceDiagram
    autonumber
    actor Admin
    participant P as AdminComplaintsPanel
    participant D as ComplaintDAO
    participant DB as MySQL
    participant N as NotificationDAO
    participant M as EmailService

    Admin->>P: Select complaint and click In Progress, Resolved or Reject
    P->>Admin: Prompt for remarks
    Admin-->>P: Remarks, possibly blank
    P->>D: updateStatus(admin, complaintId, newStatus, remarks)
    D->>D: Check newStatus is one of the four ENUM values
    D->>DB: setAutoCommit(false)
    D->>DB: SELECT status, dept_id, citizen_id, tracking_id, subject ... FOR UPDATE OF c
    DB-->>D: Current row, locked for this transaction

    alt officer and department mismatch
        D->>DB: rollback()
        D-->>P: SQLException: complaint belongs to another department
    else authorized
        D->>DB: SET @current_admin_id = admin.id
        D->>DB: UPDATE complaints SET status, admin_remarks, assigned_admin_id
        DB->>DB: trg_complaint_before_update sets or clears resolved_at
        DB->>DB: trg_complaint_after_update inserts a history row when status changed

        alt status really changed
            D->>DB: SELECT latest history row to verify the trigger wrote it
            D->>N: insert STATUS_CHANGED, RESOLVED or REJECTED notification
            N->>DB: INSERT notifications on the same connection
            D->>DB: Read citizen email for the post-commit message
            D->>DB: commit()
            D->>M: sendStatusUpdate after commit
            M-->>Admin: Email is asynchronous and best-effort
        else same status, remark-only update
            D->>DB: commit()
            Note over D,M: No history row, no notification and no email.
        end

        D-->>P: true
        P->>P: Refresh table and status history
    end

    D->>DB: finally: SET @current_admin_id = NULL and restore autoCommit
```

The status update uses `SELECT ... FOR UPDATE OF c` to lock the complaint row.
That prevents two administrators from changing the same complaint at the same
time. The transaction then checks department authorization, updates the row,
verifies that the trigger wrote the expected history row, inserts the
notification, and commits. Any failure rolls back the whole unit.

### Isolation caveat

`DatabaseManager` exposes one shared `Connection`. The desktop application
does not run concurrent database work on the EDT or in the email worker, so
transactions are effectively serialized. This is acceptable for a single-user
desktop project but would need a connection pool and per-request connections in
a multi-user server.

## B.11 Audit trail and append-only protection

`complaint_status_history` stores one row per real status change and one row
for the initial submission. It records the old and new status, the responsible
administrator (or `NULL`), remarks, and the timestamp.

The triggers make the log trustworthy:

- The application cannot skip the audit row by forgetting to insert it; the
  database writes it.
- The application cannot rewrite or delete history through normal SQL; T4 and
  T5 reject it.
- The DAO verifies the newest history row after an update, adding an
  application-level check on top of the trigger.

Remark-only updates do not create history rows because T3 fires only when the
status actually changes.

## B.12 Department and category mapping

```
complaints.category_id → categories.category_id
categories.dept_id     → departments.dept_id
```

Consequences:

- A complaint inherits its department from its category.
- An officer's `admins.dept_id` is compared with the department derived from
  the complaint's category.
- Department-scoped lists use `vw_complaint_details.dept_id`.
- Reports group and filter by the derived department.
- The normalized design avoids storing the same department on every complaint.

## B.13 Attachment metadata and file storage

Files are stored on disk, not in MySQL:

```
uploads/<tracking-id>/attachment_01.jpg
uploads/<tracking-id>/attachment_02.mp4
```

Only metadata is stored in `complaint_attachments`: original filename, relative
path, type, size, and upload time.

Rules implemented by `AttachmentService`:

| Rule | Value |
|---|---|
| Image formats | JPG, JPEG, PNG |
| Image limit | 5 MB each |
| Video format | MP4 only |
| Video limit | 25 MB each |
| Files per complaint | 5 |
| Combined size | 50 MB |
| Storage | New `uploads/<tracking-id>/` folder |
| Cleanup | Only files copied by the failed submission; folder only if empty |
| Path safety | Resolved path must stay inside `uploads/` |

The service checks the extension and a basic file signature (JPEG, PNG, or MP4
`ftyp`). It does not fully decode the media. Existing originals are copied,
never moved or deleted. A pre-existing tracking-ID folder is never reused.

## B.14 Report query explanations

The file `report_queries.sql` contains demonstration queries. They are
read-only and are not part of database installation.

### Q1 — Complaints per department and status

- **Question:** how many complaints does each department have in each status?
- **Tables:** `complaints`, `categories`, `departments`.
- **Why JOIN:** the complaint stores only `category_id`; two joins are needed
  to reach the department name.
- **Why GROUP BY:** counts are needed per department/status pair.
- **Output:** one row per department and status with a total.
- **Concept:** multi-table join plus aggregation.

### Q2 — Average resolution time per department

- **Question:** what is the average number of hours from submission to
  resolution, per department?
- **Tables:** `complaints`, `categories`, `departments`.
- **Why JOIN:** department is derived through the category.
- **Why filter:** only `Resolved` complaints have a resolution time.
- **Why `TIMESTAMPDIFF` and `AVG`:** compute elapsed hours and average them.
- **Concept:** date/time functions with grouped aggregation.

### Q3 — Citizens with two or more complaints

- **Question:** which citizens have filed at least two complaints?
- **Source:** `vw_citizen_complaint_summary`.
- **Why the view:** it already computes totals and per-status counts, so the
  query does not repeat the `GROUP BY`.
- **Important discrepancy:** the comment says “HAVING”, but the actual query
  uses `WHERE total_complaints >= 2` on a view column. It works because the
  view has already aggregated. A direct query on `complaints` would use
  `HAVING COUNT(*) >= 2`.
- **Concept:** aggregate views and filtering on computed columns.

### Q4 — Complaints open for more than seven days

- **Question:** which Pending or In Progress complaints are older than a week?
- **Tables:** `complaints`.
- **Why date arithmetic:** `DATEDIFF(NOW(), submitted_at)` and
  `submitted_at < NOW() - INTERVAL 7 DAY` express the age condition.
- **Concept:** date functions and interval arithmetic.

### Q5 — Top categories by volume

- **Question:** which five categories receive the most complaints?
- **Tables:** `complaints`, `categories`.
- **Why JOIN/GROUP BY:** category names are needed and counts are per category.
- **Why LIMIT:** only the top five are requested.
- **Concept:** `GROUP BY` + `ORDER BY` + `LIMIT`.

### Q6 — Citizens who never filed a complaint

- **Question:** which citizens have no complaint rows?
- **Tables:** `citizens`, `complaints`.
- **Why `NOT EXISTS`:** it expresses an anti-join: keep a citizen when no
  matching complaint exists.
- **Concept:** correlated subquery / anti-join.

### Q7 — Officer workload

- **Question:** how many complaints are assigned to each administrator?
- **Tables:** `admins`, `complaints`.
- **Why LEFT JOIN:** administrators with zero assignments must still appear.
- **Why GROUP BY:** count per administrator.
- **Concept:** outer join with aggregation.

### Q8 — Full audit trail for one complaint

- **Question:** what happened to complaint 1, in order?
- **Tables:** `complaint_status_history`, `admins`.
- **Why LEFT JOIN:** `changed_by_admin_id` is NULL for citizen/system rows, so
  an inner join would drop them.
- **Why `COALESCE`:** replace the NULL administrator name with
  `Citizen / System`.
- **Concept:** audit query with an outer join and NULL handling.

### Trailing statement

`report_queries.sql` ends with:

```sql
SELECT * FROM citizen_management.citizens;
```

This is a raw verification dump, not an analytical report query. It is
documented here so the file is not misread as a ninth demonstration.

## B.15 Data integrity summary

| Integrity rule | Enforced by |
|---|---|
| Unique CNIC (13 digits) | `UNIQUE` + `CHECK` |
| Unique email per citizen/admin | `UNIQUE` |
| Valid status values | `ENUM` |
| Valid attachment types | `ENUM('IMAGE','VIDEO')` |
| Positive attachment size | `CHECK (file_size > 0)` |
| Super admin may lack a department; officer may not | `CHECK` |
| Complaint must reference existing citizen/category | Foreign keys |
| History must reference existing complaint/admin | Foreign keys |
| No cascade deletion of government records | `ON DELETE RESTRICT` |
| History cannot be edited or deleted | Triggers T4/T5 |
| One initial history row per complaint | Trigger T1 |
| `resolved_at` follows status | Trigger T2 |

---

# Part C — Java application implementation

---

## C.1 Architecture and layers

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

The application has four practical layers:

1. **Presentation** — Swing frames, panels, dialogs, tables, and forms.
2. **Application logic** — DAO classes, attachment validation/copying, PDF
   generation, and email dispatch.
3. **Persistence** — `DatabaseManager` and one shared JDBC connection.
4. **Database and local storage** — MySQL tables/views/triggers and the
   `uploads/` folder.

There is no ORM, no dependency-injection framework, and no connection pool.

## C.2 Package structure

---

```
src/citizen/
├── model/      data carriers
├── dao/        SQL access
├── util/       database, email, PDF, attachment, theme
└── ui/         Swing screens
```

| Package | Classes |
|---|---|
| `model` | `Citizen`, `Admin`, `Complaint`, `StatusHistory`, `City`, `Category`, `Department`, `Notification`, `ComplaintAttachment`, `ComplaintReportRow` |
| `dao` | `CitizenDAO`, `AdminDAO`, `ComplaintDAO`, `NotificationDAO`, `AttachmentDAO`, `ReportDAO`, `LookupDAO` |
| `util` | `DatabaseManager`, `AppTheme`, `EmailService`, `ComplaintReportPdfGenerator`, `AttachmentService` |
| `ui` | `MainFrame`, `LoginFrame`, `CitizenRegisterFrame`, `CitizenDashboardFrame`, `NotificationPanel`, `AdminMainFrame`, `AdminComplaintsPanel`, `AdminReportsPanel`, `CitizenListPanel`, `CitizenFormDialog`, `StatisticsPanel`, `HistoryTable`, `CityCombo` |

## C.3 Swing UI and event handling

---

- `MainFrame.main` verifies the database connection, then opens
  `LoginFrame`.
- `LoginFrame` has separate Admin and Citizen tabs. Successful login opens
  `AdminMainFrame` or `CitizenDashboardFrame`.
- `CitizenDashboardFrame` uses a left-side tab layout: My Profile, Edit
  Profile, My Complaints, Notifications, Submit Complaint, Track Complaint.
  It owns a header clock, a notification bell with unread badge, and a
  30-second `javax.swing.Timer` that refreshes only the badge.
- `AdminMainFrame` has Citizens, Complaints, Statistics, Reports, and About.
- `AdminComplaintsPanel` provides status filter, detail dialog, status action
  buttons, and an attachment table.
- `AdminReportsPanel` combines a department selector, a save chooser, and a
  `SwingWorker` for PDF generation.
- All Swing work and timers run on the Event Dispatch Thread. The email worker
  is the only background thread, and it never touches Swing or JDBC.

Event handling is implemented with `ActionListener` lambdas and anonymous
classes. Tables use `DefaultTableModel` and custom renderers for status
colours.

## C.4 Model classes

---

Models are plain Java objects (POJOs) with fields and getters/setters. They are
not entities managed by a framework. `Complaint` contains joined display fields
(citizen name, category name, department name, assigned admin name) that come
from `vw_complaint_details`, not from the `complaints` table.

`Notification` holds five type constants, and `ComplaintAttachment` holds
`TYPE_IMAGE` / `TYPE_VIDEO`. `Admin` holds the two role constants and
`isSuperAdmin()`.

## C.5 DAO pattern

---

Each DAO groups SQL for one area:

- `CitizenDAO` — registration, login, profile updates, password, search,
  statistics, email lookup.
- `AdminDAO` — admin login and alert-recipient selection.
- `ComplaintDAO` — submission, reads, history, status update, counts.
- `NotificationDAO` — transactional insert, inbox, unread count, mark read.
- `AttachmentDAO` — metadata insert and scoped reads.
- `ReportDAO` — department list and report rows.
- `LookupDAO` — categories, cities, provinces, complaints per department.

DAOs use `PreparedStatement` with `?` parameters. They do not build SQL from
user input. Reads use try-with-resources so statements and result sets close;
the shared connection is never closed by a DAO.

## C.6 JDBC and PreparedStatement

---

A typical read:

```java
String sql = "SELECT * FROM vw_complaint_details WHERE citizen_id=? ORDER BY submitted_at DESC";
try (PreparedStatement ps = con.prepareStatement(sql)) {
    ps.setInt(1, citizenId);
    try (ResultSet rs = ps.executeQuery()) {
        // map rows
    }
}
```

A typical insert with a generated key:

```java
try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
    ps.executeUpdate();
    try (ResultSet keys = ps.getGeneratedKeys()) {
        if (keys.next()) id = keys.getInt(1);
    }
}
```

Prepared statements provide type-safe parameter binding and protect against SQL
injection. The placeholder approach is also used for status filters, department
filters, tracking IDs, and report department IDs.

## C.7 Connection management

---

`DatabaseManager` loads configuration in this order:

1. `-Didentix.config=/path/to/db.properties`
2. `./db.properties`
3. `db.properties` on the classpath
4. `IDENTIX_DB_HOST`, `IDENTIX_DB_PORT`, `IDENTIX_DB_NAME`,
   `IDENTIX_DB_USER`, `IDENTIX_DB_PASSWORD`

It builds the JDBC URL with `useSSL=false`, `serverTimezone=UTC`, and
`allowPublicKeyRetrieval=true`. `getConnection()` returns a shared static
connection and reopens it if it is null, closed, or invalid. DAO helpers never
close it. `closeConnection()` is available for shutdown.

This design is simple and appropriate for a single-user desktop application.
It would not be safe for a multi-user server.

## C.8 Transaction handling

---

All transaction methods follow the same pattern:

```java
Connection con = DatabaseManager.getConnection();
boolean oldAuto = con.getAutoCommit();
con.setAutoCommit(false);
try {
    // SQL work
    con.commit();
} catch (SQLException ex) {
    con.rollback();
    throw ex;
} finally {
    con.setAutoCommit(oldAuto);
}
```

`ComplaintDAO.submitComplaint` adds file cleanup rules and a
`commitAttempted` flag. `updateStatus` also clears `@current_admin_id` in
`finally`.

## C.9 Authentication

---

- Salt: 16 random bytes rendered as 32 hex characters.
- Hash: `SHA-256(salt + password)`, rendered as 64 hex characters.
- Verification: recompute and compare with `MessageDigest.isEqual`, a
  constant-time comparison.
- Admin login: `username = ? AND is_active = 1`.
- Citizen login: `email = ? AND is_active = 1`.
- Registration: UI checks the 13-digit CNIC and password confirmation; MySQL
  enforces the CNIC pattern and unique email/CNIC.

Salted SHA-256 prevents identical passwords from producing identical stored
hashes. It is not a dedicated password-hashing algorithm such as bcrypt or
Argon2; that remains a future improvement.

## C.10 Authorization

---

```mermaid
%% IDENTIX role-based data access.
%% Evidence: LoginFrame, CitizenDashboardFrame (tracking ownership),
%% ComplaintDAO.getComplaints and updateStatus,
%% ReportDAO.getAvailableDepartments and resolveDepartmentId,
%% AttachmentDAO.getForComplaint, NotificationDAO citizen scoping,
%% AdminDAO.login and CitizenDAO.login.
flowchart LR

    subgraph ROLES["Authenticated roles"]
        CIT["Citizen<br/>email + password"]
        SA["Super Admin<br/>SUPER_ADMIN"]
        OFF["Department Officer<br/>DEPT_OFFICER"]
    end

    subgraph UI["Swing entry points"]
        CUI["CitizenDashboardFrame<br/>profile, complaints, notifications,<br/>submit, track"]
        AUI["AdminMainFrame<br/>citizens, complaints,<br/>statistics, reports"]
    end

    subgraph ENFORCEMENT["DAO and UI enforcement"]
        CIT_SCOPE["Citizen-scoped access<br/>citizen_id = logged-in id<br/>NotificationDAO scoping<br/>tracking ownership check"]
        COMPLAINT_SCOPE["ComplaintDAO.getComplaints<br/>officer filter: dept_id = ?"]
        UPDATE_SCOPE["ComplaintDAO.updateStatus<br/>department check after row lock"]
        REPORT_SCOPE["ReportDAO<br/>officer department mismatch rejected<br/>before the report query"]
        ATTACH_SCOPE["AttachmentDAO.getForComplaint<br/>department check before file access"]
    end

    DB[("MySQL citizen_management")]

    CIT -->|"citizen login"| CUI
    SA -->|"admin login"| AUI
    OFF -->|"admin login"| AUI

    CUI --> CIT_SCOPE
    AUI --> ROLE{"admin.isSuperAdmin()"}

    ROLE -->|"true"| ALL["Super Admin scope<br/>all departments, all complaints,<br/>any report, any attachment"]
    ROLE -->|"false"| OWN["Officer scope<br/>only admin.dept_id"]

    CUI --> DB
    CIT_SCOPE --> DB
    ALL --> COMPLAINT_SCOPE
    ALL --> UPDATE_SCOPE
    ALL --> REPORT_SCOPE
    ALL --> ATTACH_SCOPE
    OWN --> COMPLAINT_SCOPE
    OWN --> UPDATE_SCOPE
    OWN --> REPORT_SCOPE
    OWN --> ATTACH_SCOPE

    COMPLAINT_SCOPE --> DB
    UPDATE_SCOPE --> DB
    REPORT_SCOPE --> DB
    ATTACH_SCOPE --> DB
```

Enforcement points:

| Area | Rule | Code |
|---|---|---|
| Complaint list | Officer sees only `dept_id = own` | `ComplaintDAO.getComplaints` |
| Status update | Lock row, then compare department | `ComplaintDAO.updateStatus` |
| Reports | Officer department mismatch rejected before query | `ReportDAO.resolveDepartmentId` |
| Attachments | Department verified before reading metadata/files | `AttachmentDAO.getForComplaint` |
| Citizen complaints | Filtered by logged-in citizen id | `ComplaintDAO.getComplaintsByCitizen` |
| Tracking | Ownership check after lookup | `CitizenDashboardFrame.doTrack` |
| Notifications | All reads and marks scoped by citizen id | `NotificationDAO` |

The UI also hides or scopes choices, but the DAO checks are the real control.

## C.11 Notifications

---

`NotificationDAO.insert(Connection, ...)` uses the caller's transaction and
never commits or closes the connection. This keeps the notification atomic
with registration, submission, or status change.

Citizen UI behavior:

- The Notifications tab lists type, title, message, received time, and read
  status.
- Unread rows are bold and highlighted.
- Refresh reloads the list; Mark Read updates one row; Mark All Read updates
  all rows for that citizen.
- Opening the tab does not mark anything read.
- The header badge shows the unread count and refreshes every 30 seconds.

Notification types: `REGISTRATION`, `COMPLAINT_SUBMITTED`, `STATUS_CHANGED`,
`RESOLVED`, `REJECTED`.

## C.12 Email service

---

`EmailService` reads `mail.properties` or `IDENTIX_MAIL_*` environment
variables. `mail.enabled=false` is the safe default.

Behavior:

- Sending runs on a single daemon worker named `identix-email`.
- Calls are made only after a database commit.
- The worker never uses Swing or the shared JDBC connection.
- Failures are logged and swallowed; they never roll back a committed
  complaint or status change.
- There is no durable retry queue.

Messages:

- Citizen submission confirmation with tracking ID, subject, category,
  department, and Pending status.
- Status update email; Resolved and Rejected use dedicated wording.
- Admin new-complaint alert to active super admins and the responsible active
  department officer(s).
- Registration welcome email sent to citizens after successful self-registration.
  Triggered from `CitizenRegisterFrame.doRegister()` after `dao.addCitizen()`
  commits. Uses the existing asynchronous `EmailService` mechanism. No-op when
  `mail.enabled=false`. Email failures do not undo a successfully registered
  citizen. Admin-created citizen accounts (via `CitizenDAO.addCitizen()` directly)
  do not receive this welcome message. The plain-text message welcomes the
  citizen, confirms account creation, and mentions the ability to log in to
  submit and track complaints. No passwords, CNIC numbers, salts, or hashes
  are included in the message.

Recipients come from `admins.email`, `admins.role`, and `admins.dept_id`.
`departments.contact_email` is not used for alerts.

## C.13 PDF generation

---

Flow:

1. `AdminReportsPanel` asks `ReportDAO` for allowed departments.
2. On Generate, the DAO runs the report query **before** the worker starts.
3. A `JFileChooser` selects the destination; an existing file requires explicit
   overwrite confirmation.
4. A `SwingWorker` calls `ComplaintReportPdfGenerator.generate`.
5. The generator writes to a temporary file in the destination folder and
   moves it into place only after success.

PDF properties:

- A4 portrait, multi-page, measured text wrapping.
- Embedded DejaVu Sans regular and bold.
- Latin/English text policy; non-Latin scripts and emoji are rejected with a
  clear error.
- Footer `Page X of Y` on every page.
- Complaint headings stay with their first section heading and `Name:` field.
- Default filename:
  `IDENTIX_<Department>_Complaints_<yyyyMMdd_HHmmss>.pdf`.

Report contents include citizen/contact details, city/province, tracking ID,
category, subject, description, status, assigned officer, remarks, and dates.
Reports are department-wide and newest first; there are no date-range filters.

## C.14 Attachment service and file handling

---

`AttachmentService` validates the selection before submission and again while
copying. It checks:

- Allowed extension and basic file signature.
- Readable, non-empty regular file.
- Per-file size (5 MB image, 25 MB video).
- Maximum five files and 50 MB combined.
- Duplicate filenames and the same source file selected twice.

Copy behavior:

- A new `uploads/<tracking-id>/` folder is created.
- Files are copied, never moved.
- An existing tracking-ID folder is refused, not reused.
- Stored names are unique; a numeric suffix is added if needed.
- On failure, only files created by that call are removed; the folder is
  removed only if empty.

`AttachmentDAO.getForComplaint` verifies the complaint's department before
returning rows. The admin detail dialog previews JPG/JPEG/PNG with `ImageIO`
and opens MP4 through `Desktop.open`. Stored paths are resolved and must stay
inside `uploads/` before any file is opened.

## C.15 Java-to-database integration examples

---

**Tracking ID generation** — the DAO inserts a temporary UUID, reads the
generated integer key, and updates the row to
`CMP-<year>-<id padded to 6 digits>`. This is unique even with concurrent users
or deleted rows, unlike `COUNT(*) + 1`.

**Department scoping** — the admin list appends `AND dept_id=?` for officers
and reads from `vw_complaint_details`.

**Status history** — the database trigger writes the history row; the Java code
sets `@current_admin_id` so the trigger can attribute the change.

**Notification atomicity** — the notification insert uses the same connection
and transaction as the parent operation.

**Report query** — `ReportDAO` joins `vw_complaint_details` to `citizens`,
`cities`, and `provinces` to add contact and location fields.

## C.16 Error handling and user feedback

---

- DAOs throw `SQLException` with readable messages.
- UI panels catch exceptions and show `JOptionPane` warnings or errors.
- Validation messages are specific: CNIC format, password mismatch, file type,
  file size, file count, combined size, missing selection.
- Login failures show a generic invalid-credentials message.
- Attachment preview/open failures show a message instead of crashing.
- PDF generation failures delete the temporary file and report the cause.
- Email failures are logged, not shown to the user, because email is
  best-effort.

---

# Part D — Verification, limitations and future scope

---

## D.1 Testing approach

Testing was manual and functional, performed by the project owner on the
current working copy. There is no automated test suite and `test/` is empty.
The evidence for each feature is runtime behavior plus the recorded results
below.

## D.2 Confirmed results

---

### Build

---

- `ant clean compile` succeeded with **35** source files.
- Toolchain: NetBeans-bundled **JDK 26.0.1**, source/target Java 11.
- Only the existing Java 11 module-location warning appeared.

### In-app notifications

---

Confirmed:

- Registration welcome notification.
- Complaint submission notification.
- In Progress, Resolved, and Rejected notifications.
- Mark Read and Mark All Read.
- Persistence after restart.
- Separation between citizen accounts.
- Header unread counter and notification panel.

### Email notifications

---

Confirmed citizen emails:

- Complaint submitted.
- Status changed to In Progress.
- Complaint Resolved.
- Complaint Rejected.
- Registration welcome email successfully received after citizen self-registration
  with email enabled. One welcome email was received for the tested registration.
- Registration succeeded with email disabled, without sending a welcome email.

Confirmed admin alerts:

- Super Admin receives new-complaint alerts.
- Water Supply and Electricity department routing passed.

Not individually tested: Gas, Sanitation, Roads & Infrastructure, and General
Administration admin alert routes. SMTP failure scenario was not manually tested.

### PDF reports

---

Confirmed:

- Super Admin reports for Water Supply (3 complaints, 2 pages), Sanitation
  (1 complaint, 1 page), and Roads & Infrastructure (2 complaints, 1 page)
  after the final pagination fix.
- Electricity report (6 complaints, 3 pages) during earlier testing.
- Water Supply officer report for their own department (3 complaints, 2 pages).
- Standalone PDF checks for wrapping, page numbering, heading keep-with-next,
  rejected scripts/emoji, rejected missing glyph, overwrite protection, and
  temporary-file cleanup.

### Attachments

---

Functionally confirmed by the owner:

- Submission and local storage.
- Administrator attachment listing.
- In-app JPG/JPEG/PNG preview.
- MP4 opening with the system default player.

Not individually recorded: every size/count limit, corrupt or mismatched file,
duplicate filename, missing-file case, rollback path, and officer
department-isolation bypass.

### Test database configuration

---

A separate manual test-only administrator/email setup was applied to the test
database, producing seven active administrators. It is not part of standard
installation. The standard `database_setup.sql` seeds four administrators.

## D.3 Not verified

---

- Exhaustive attachment edge cases and authorization-bypass attempts.
- Direct unauthorized-department runtime bypass for PDF reports (code review
  confirmed the DAO check).
- Direct unauthorized-department attachment read (code review confirmed the DAO
  check).
- Four of six admin alert routes.
- Java 11 runtime execution.
- Automated regression coverage.

## D.4 Database safety

---

- `database_setup.sql` creates `citizen_management` but does **not** drop an
  existing database. It fails if the database already exists.
- Run it only on a fresh MySQL instance.
- `notifications.sql` and `complaint_attachments.sql` are additive and
  re-runnable.
- No standard script deletes complaint, citizen, notification, or attachment
  data.
- Back up MySQL and `uploads/` together; restoring only MySQL leaves attachment
  paths pointing to missing files.
- Do not run personal test scripts as part of installation.

## D.5 Known limitations

---

- Desktop-only; no web or mobile client.
- Local attachments only; no cloud storage or remote access.
- Citizens cannot reopen their own attachments after submission.
- A hard crash between file copy and commit can leave an orphan
  `uploads/<tracking-id>/` folder.
- Email is best-effort, asynchronous, and has no durable retry queue.
- Notifications are not pushed; the badge polls every 30 seconds.
- PDF reports reject non-Latin scripts and have no date-range filters.
- Passwords use salted SHA-256, not bcrypt/Argon2.
- One shared JDBC connection; designed for one desktop user.
- The working directory must be the project root.
- MP4 playback depends on an operating-system player.
- The status model is validated by value, not by a transition matrix.
- No automated tests; no Java 11 runtime verification.
- No project-level license.

## D.6 Deferred features

---

- Web version (last planned feature).
- Citizen viewing of their own attachments.
- Optional startup sweep for orphan attachment folders.
- Real-time notifications instead of polling.
- Durable email retry/monitoring.
- Manual purge policy for permanent notifications.
- Schema alignment so `database_setup.sql` creates the two migration tables
  directly.
- Documentation refresh of the stale `database_setup.sql` header.

## D.7 Future improvements

---

- Replace SHA-256 with bcrypt/Argon2 and add password-strength rules.
- Add a connection pool and per-request connections for a server deployment.
- Add automated DAO and integration tests.
- Add report date filters and summary totals.
- Add attachment cleanup tooling and citizen attachment download.
- Add pagination to large complaint lists.
- Package the application with a launcher and bundled runtime.
- Add structured logging for email and database failures.

## D.8 Diagram-to-source evidence checklist

---

| Diagram element | Evidence in the repository |
|---|---|
| 10 entities and columns | `database_setup.sql` (`CREATE TABLE` for 8 tables), `notifications.sql`, `complaint_attachments.sql` |
| Primary keys, unique keys, `CHECK` constraints | Same SQL files |
| Foreign keys and `ON DELETE`/`ON UPDATE` actions | Same SQL files; note `admins.dept_id` has no explicit action |
| Cardinalities and optional relationships | Column nullability plus FK definitions |
| Trigger-generated initial history row | `trg_complaint_after_insert` |
| History rows on status change | `trg_complaint_after_update` |
| `resolved_at` behavior | `trg_complaint_before_update` |
| Append-only audit guard | `trg_history_block_update`, `trg_history_block_delete` |
| View definitions | `vw_citizen_complaint_summary`, `vw_complaint_details` |
| Submission transaction and cleanup | `ComplaintDAO.submitComplaint` |
| Attachment copy and metadata | `AttachmentService.copyIntoComplaintFolder`, `AttachmentDAO.insertBatch` |
| Status update and row lock | `ComplaintDAO.updateStatus` (`FOR UPDATE OF c`) |
| Notification insertion | `NotificationDAO.insert` and callers |
| Email flow and recipients | `EmailService`, `AdminDAO.getAlertRecipients` |
| Department scoping | `ComplaintDAO.getComplaints`, `ReportDAO`, `AttachmentDAO` |
| Citizen scoping | `ComplaintDAO.getComplaintsByCitizen`, `NotificationDAO`, `CitizenDashboardFrame.doTrack` |
| Swing entry points | `MainFrame`, `LoginFrame`, `CitizenDashboardFrame`, `AdminMainFrame`, `AdminComplaintsPanel`, `AdminReportsPanel` |
| Shared connection and config | `DatabaseManager` |
| Attachment limits and path safety | `AttachmentService` constants and `resolveStoredPath` |
| PDF layout and font policy | `ComplaintReportPdfGenerator`, `AdminReportsPanel` |
| Build and dependencies | `project.properties`, `manifest.mf`, `lib/`, `lib/licenses/README.md` |

The standalone Mermaid sources in `docs/diagrams/` and the embedded blocks in
this document and `README.md` must stay byte-identical. Update both when the
schema or code changes.
