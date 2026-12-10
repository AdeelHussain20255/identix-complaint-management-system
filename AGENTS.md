# AGENTS.md — IDENTIX Project Context

This file is permanent context for OpenCode sessions working on IDENTIX.
Read it before making changes. It records what is actually implemented,
what is only planned, and which decisions are still open.

> Labels used below:
> - **COMPLETED** — implemented in the current source tree.
> - **VERIFIED (build)** — confirmed only by compilation.
> - **RUNTIME-TESTED** — confirmed at runtime by the user.
> - **NOT RUNTIME-TESTED** — no runtime/database test has been confirmed.
> - **PLANNED** — not implemented.
> - **UNRESOLVED** — decision still needed.

---

## 1. Project overview

**IDENTIX** is a Citizen Complaint Management System for the CS-2104 Database
Systems course. It is a desktop application with two roles:

- **Citizen** — self-registers, logs in, manages a profile, submits complaints
  (optionally with JPG/JPEG/PNG images and MP4 videos), tracks complaint
  status, reads permanent in-app notifications, and receives email updates for
  complaint submission and status changes.
- **Admin** — `SUPER_ADMIN` or `DEPT_OFFICER`; views citizens, views complaints
  (department-scoped for officers), reviews complaint attachments (image
  preview in-app, MP4 in the system player), changes complaint status, adds
  remarks, views statistics, generates department-wise PDF complaint reports,
  and receives new-complaint email alerts.

### Technology stack

| Area | Technology |
|---|---|
| Language | Java (source/target **11** in `nbproject/project.properties`) |
| UI | Java Swing (AWT/Swing, no external UI framework) |
| Database | MySQL 8 (`citizen_management`), InnoDB tables |
| DB access | Plain JDBC (`mysql-connector-j`), no ORM |
| Email | JavaMail `1.6.2` + Java Activation `1.2.0`; Gmail SMTP (`smtp.gmail.com:587`, STARTTLS) |
| Complaint media | Local file system (`uploads/<tracking id>/`); JDK `ImageIO` for image preview and `Desktop.open` for MP4; no media library |
| PDF reports | Apache PDFBox `3.0.8` + PDFBox IO `3.0.8` + FontBox `3.0.8` + Commons Logging `1.4.0`; embedded DejaVu Sans fonts |
| Build | Apache Ant / NetBeans Ant project (`build.xml` + `nbproject/build-impl.xml`); verified with the NetBeans-bundled **JDK 26.0.1** toolchain targeting Java 11 |
| Runtime | Java 11 bytecode; a Java 11 runtime has **not** been separately verified |
| IDE | Apache NetBeans (project files present) |
| DB tool | MySQL Workbench |
| Entry point | `citizen.ui.MainFrame` (`project.properties: main.class`) |

No Maven/Gradle, no Spring, no web framework, no ORM, no connection pool.
Email uses JavaMail + Gmail SMTP; there is no separate email-service framework.
PDF reports use PDFBox directly; there is no separate report-generation framework.

---

## 2. Repository layout and important Java classes

```
IDENTIX/
├── AGENTS.md
├── README.md
├── build.xml
├── database_setup.sql          (fresh install only; creates DB/tables/triggers/views; no DROP statement)
├── notifications.sql           (additive migration; creates the notifications table)
├── complaint_attachments.sql   (additive migration; creates the complaint_attachments table)
├── admin_email_test_setup.sql (manual, re-runnable test-only admin/email setup)
├── sample_data.sql             (optional demo data)
├── report_queries.sql          (viva/report SQL queries; read-only demonstrations)
├── db.properties.example       (template; real db.properties is git-ignored)
├── mail.properties.example     (email template; real mail.properties is git-ignored)
├── assets/                     (identix-hero.gif, identix-hero.png — README banner, docs only)
├── docs/
│   ├── IDENTIX_PRD.md          (product requirements, database/Java design, verification)
│   └── diagrams/               (six editable Mermaid sources; embedded copies must stay byte-identical)
├── manifest.mf
├── lib/                        (all seven runtime JARs present: Connector/J, JavaMail, Activation, PDFBox, PDFBox IO, FontBox, Commons Logging; licenses/ contains their texts)
├── uploads/                    (runtime copy of complaint media; git-ignored, never committed)
├── nbproject/                  (NetBeans Ant project metadata)
├── test/                       (no automated test suite)
└── src/citizen/
    ├── model/
    ├── dao/
    ├── util/
    ├── resources/
    │   └── fonts/              (DejaVuSans.ttf, DejaVuSans-Bold.ttf, DejaVu-LICENSE.txt)
    └── ui/
```

### `src/citizen/util`

| Class | Responsibility |
|---|---|
| `DatabaseManager` | Loads DB config (from `db.properties`, `-Didentix.config`, classpath, or `IDENTIX_DB_*` env vars). Holds one shared static JDBC `Connection`. Salted SHA-256 password hashing (`generateSalt`, `hashPassword`, `verifyPassword`), `getConnection`, `initializeDatabase`, `closeConnection`. |
| `AppTheme` | Central colour palette, fonts, and button factories used by all Swing screens. |
| `EmailService` | Gmail SMTP email sender. Loads config from `mail.properties`, `-Didentix.mail.config`, classpath, or `IDENTIX_MAIL_*` env vars. Sends asynchronously on a single daemon worker; never uses the EDT or the shared JDBC connection. Sending is post-commit and failure-isolated. |
| `ComplaintReportPdfGenerator` | Builds A4 multi-page department complaint PDFs with PDFBox. Loads embedded DejaVu fonts, enforces the Latin/English text and font-glyph policy, wraps long text, adds `Page X of Y`, and writes through a temporary file with overwrite protection. |
| `AttachmentService` | Local complaint media validation and storage. Enforces the JPG/JPEG/PNG (5 MB), MP4 (25 MB), five-file and 50 MB combined limits, checks extension and basic file signature, copies selected files into a **new** `uploads/<tracking id>/` folder, returns metadata rows, resolves stored relative paths safely inside `uploads/`, and refuses to reuse a pre-existing tracking-ID folder. On failure it removes only the files copied by that submission and the folder only if empty. Uses only the JDK (no media library). |

### `src/citizen/model`

| Class | Responsibility |
|---|---|
| `Citizen` | Citizen record (id, CNIC, name, gender, DOB, contact, city/province, active flag, password hash/salt, registered date). |
| `Admin` | Admin record (id, username, name, email, role, deptId/deptName, active). `isSuperAdmin()`, `getRoleLabel()`. |
| `Complaint` | Complaint record with joined display fields (citizen name, category, department, assigned admin) and timestamps. |
| `StatusHistory` | One row of the complaint audit trail. |
| `City` | Lookup city + province. |
| `Category` | Lookup category + owning department. |
| `Department` | Department lookup (id, name). |
| `ComplaintReportRow` | One PDF-report row containing citizen/contact, city/province, complaint, assignment, remarks, and timestamp fields. |
| `Notification` | One notification row; holds the five type constants (`REGISTRATION`, `COMPLAINT_SUBMITTED`, `STATUS_CHANGED`, `RESOLVED`, `REJECTED`). |
| `ComplaintAttachment` | One media attachment row: id, complaint id, original filename, relative path, `IMAGE`/`VIDEO` type, size in bytes, uploaded timestamp. No binary media is stored in MySQL. |

### `src/citizen/dao`

| Class | Responsibility |
|---|---|
| `CitizenDAO` | `addCitizen` (transactional; also inserts welcome notification), `login`, `getAllCitizens`, `getCitizenById`, `searchCitizens`, `updateCitizen`, `updatePassword`, `deactivateCitizen`, statistics helpers, and `getEmailById` for the email flow. |
| `AdminDAO` | Admin salted-login plus `getAlertRecipients(Connection, int deptId)` for new-complaint alerts (active super admins + active officers for the department). |
| `ComplaintDAO` | `submitComplaint` (transactional; inserts submission notification and sends post-commit citizen/admin emails), `submitComplaint(Complaint, List<File>)` (same transaction, copies complaint media into a new `uploads/<tracking id>/`, inserts attachment metadata on the same connection, removes only the files copied by that submission on pre-commit failure, and preserves files if `commit()` throws because the outcome is unknown), `getAllComplaints`, `getComplaintsByStatus`, `getComplaintsByCitizen`, `getByTrackingId`, `getHistory`, `updateStatus` (transactional; inserts status notification and sends a post-commit status email), `getStatusCounts`. |
| `AttachmentDAO` | `insertBatch(Connection, int, List<ComplaintAttachment>)` inserts metadata on the caller's transaction connection (never commits/closes it). `getForComplaint(Admin, int)` verifies complaint department and returns attachments; super admins may read any complaint, officers only their own department. |
| `LookupDAO` | Read-only categories, cities, provinces, complaints-per-department. |
| `NotificationDAO` | Citizen notification inbox: transactional insert, list, unread count, mark-read, mark-all-read. No delete. |
| `ReportDAO` | Department list and department-scoped complaint report retrieval. Uses parameterized SQL; super admins may report on any department, officers only their own. Rejects an officer department mismatch before preparing the report query. |

### `src/citizen/ui`

| Class | Responsibility |
|---|---|
| `MainFrame` | Application entry point (`main`). Verifies DB connectivity, then opens `LoginFrame`. |
| `LoginFrame` | Admin/Citizen login tabs; links to citizen registration. |
| `CitizenRegisterFrame` | Citizen self-registration form; calls `CitizenDAO.addCitizen`. |
| `CitizenDashboardFrame` | Citizen portal with tabs: My Profile, Edit Profile, My Complaints, **Notifications**, Submit Complaint, Track Complaint. Owns the header clock, **notification bell + unread badge**, and the **30-second Swing Timer**. The Submit Complaint tab includes the optional **local attachment picker** (multi-select, filename/type/size list, remove-before-submit, limit validation). |
| `NotificationPanel` | Citizen notification inbox UI (table, Refresh, Mark Read, Mark All Read). |
| `AdminMainFrame` | Admin portal with tabs: Citizens, Complaints, Statistics, Reports, About. |
| `AdminComplaintsPanel` | Admin complaint table, detail view, status change buttons (Resolved / In Progress / Reject). The View Detail dialog lists complaint attachments and previews JPG/JPEG/PNG inside Swing; MP4 opens through the system default player. |
| `AdminReportsPanel` | Admin Reports tab: role-scoped department selector, PDF generation, `JFileChooser` save flow, overwrite confirmation, and `SwingWorker` rendering. |
| `CitizenListPanel` | Admin citizen table, search, add/edit/deactivate. |
| `CitizenFormDialog` | Add/edit citizen dialog used by admin. |
| `StatisticsPanel` | Admin statistics. |
| `HistoryTable` | Read-only complaint status-history table (audit trail). |
| `CityCombo` | City dropdown helper (province derived from city). |

### Documentation map and academic context

| Path | Purpose |
|---|---|
| `README.md` | Zero-to-running project introduction, setup, demo accounts, database overview, testing status, licensing. |
| `docs/IDENTIX_PRD.md` | Four-part PRD: product requirements, database design/implementation (primary focus), Java implementation, verification/limitations. Includes the diagram-to-source evidence checklist. |
| `docs/diagrams/er-diagram.mmd` | Complete 10-table ER diagram with keys and cardinalities. |
| `docs/diagrams/system-architecture.mmd` | Swing UI, DAO/util layers, shared JDBC connection, MySQL objects, local storage, optional SMTP. |
| `docs/diagrams/complaint-lifecycle.mmd` | Reachable status values and trigger behavior; no invented transition matrix. |
| `docs/diagrams/complaint-submission-sequence.mmd` | Submission transaction, temporary tracking ID, optional attachment copy, notification, commit, cleanup. |
| `docs/diagrams/status-update-sequence.mmd` | Row lock, department authorization, trigger-written audit row, notification, commit, post-commit email. |
| `docs/diagrams/role-based-access.mmd` | Citizen, Super Admin, and Department Officer scoping with DAO enforcement points. |

Rules for these docs:

- The current source tree and SQL scripts are authoritative. Do not copy
  outdated presentation claims into documentation.
- Each `.mmd` source must stay **byte-identical** to its embedded Mermaid block
  in `README.md` and `docs/IDENTIX_PRD.md`; update both together.
- README embeds only the ER, architecture, and lifecycle diagrams; the PRD
  embeds all six.
- Generated PDFs, complaint media, real credentials, and personal test email
  addresses must never be added to documentation.

Academic context recorded for these documents:

- University: Dawood University of Engineering & Technology.
- Department: Computer Science.
- Course: Database Systems (CS-2104), third semester.
- Lecturer: Engr. Poonam K.K.
- Group: Saim Arshad (25F-CS-168, leader), Umayma Ahsan (25F-CS-174),
  Muhammad Anas (25F-CS-183), Mir M. Sarmad Ali (25F-CS-149),
  Muhammad Ibrahim (25F-CS-138), Adeel Hussain (25F-CS-170).

---

## 3. Database structure and relationships

Database name: `citizen_management` (utf8mb4 / utf8mb4_unicode_ci).
The core schema is defined in `database_setup.sql`. The `notifications` table is
created by the additive `notifications.sql` migration and
`complaint_attachments` by the additive `complaint_attachments.sql` migration;
`database_setup.sql` currently creates **neither** table. A fresh installation
must execute `database_setup.sql` first, then `notifications.sql`, then
`complaint_attachments.sql`.

`database_setup.sql` is a fresh-install script: it issues `CREATE DATABASE` and
contains **no `DROP` statement**, despite its stale header comment. It fails if
`citizen_management` already exists; do not run it against a database
containing real data.

### Tables

| Table | Primary key | Important columns / foreign keys |
|---|---|---|
| `provinces` | `province_id` | `name` UNIQUE |
| `cities` | `city_id` | `name`, `province_id` → `provinces` (`ON DELETE RESTRICT`) |
| `departments` | `dept_id` | `name` UNIQUE, `description`, `contact_email` |
| `categories` | `category_id` | `name` UNIQUE, `dept_id` → `departments` (`ON DELETE RESTRICT`) |
| `admins` | `id` | `username` UNIQUE, `password_hash`, `salt`, `full_name`, `email` UNIQUE, `role` ENUM(`SUPER_ADMIN`,`DEPT_OFFICER`), `dept_id` → `departments`, `is_active`, `created_at`. CHECK: super admin may have NULL dept; officer must have dept. |
| `citizens` | `id` | `cnic` CHAR(13) UNIQUE, names, `gender` ENUM, `date_of_birth`, `email` UNIQUE, `phone`, `address`, `city_id` → `cities` (`ON UPDATE CASCADE`), `password_hash`, `salt`, `is_active`, `registered_date`. CHECK: CNIC is 13 digits. |
| `complaints` | `id` | `tracking_id` UNIQUE (`CMP-YYYY-NNNNNN`), `citizen_id` → `citizens`, `category_id` → `categories`, `subject`, `description`, `status` ENUM(`Pending`,`In Progress`,`Resolved`,`Rejected`), `assigned_admin_id` → `admins` (nullable), `admin_remarks`, `submitted_at`, `updated_at`, `resolved_at`. FKs use `ON DELETE RESTRICT ON UPDATE CASCADE`. |
| `complaint_status_history` | `history_id` | `complaint_id` → `complaints`, `old_status` (NULL for first row), `new_status`, `changed_by_admin_id` → `admins` (NULL = citizen/system), `remarks`, `changed_at`. FKs use `ON DELETE RESTRICT ON UPDATE CASCADE`. Append-only via triggers. |
| `notifications` | `notification_id` | Created by `notifications.sql`. `citizen_id` → `citizens` (`ON DELETE RESTRICT ON UPDATE CASCADE`), `complaint_id` → `complaints` (nullable, `ON DELETE RESTRICT ON UPDATE CASCADE`), `notification_type` ENUM(`REGISTRATION`,`COMPLAINT_SUBMITTED`,`STATUS_CHANGED`,`RESOLVED`,`REJECTED`), `title`, `message`, `is_read` default 0, `created_at`. Indexes: `(citizen_id,is_read,created_at)`, `(complaint_id)`. |
| `complaint_attachments` | `attachment_id` | Created by `complaint_attachments.sql`. `complaint_id` → `complaints` (`ON DELETE RESTRICT ON UPDATE CASCADE`), `file_name` (original name), `file_path` (relative path such as `uploads/CMP-2026-000021/attachment_01.jpg`), `file_type` ENUM(`IMAGE`,`VIDEO`), `file_size` BIGINT bytes, `uploaded_at`. Unique `file_path`, index on `complaint_id`, `CHECK (file_size > 0)`. Files themselves stay on disk; no BLOB data. |

### Relationships (text diagram)

```
provinces 1 ──< cities 1 ──< citizens 1 ──< complaints >──1 categories >──1 departments
                                                    │                         ▲
                                                    │                         │
                                                    └── assigned_admin_id ──> admins >── dept_id ── departments
                                                    │
                                                    └──< complaint_status_history >── changed_by_admin_id ──> admins
citizens 1 ──< notifications >──0..1 complaints
complaints 1 ──< complaint_attachments
```

Key points:
- Department is **not** stored on `complaints`; it is derived through
  `categories.dept_id` (3NF).
- Citizens are **soft-deleted** via `is_active`; they are not physically deleted.
- Complaints are government records and are not physically deleted by the app.
- PDF reports add no database tables; `ReportDAO` reads `vw_complaint_details`
  and joins `citizens`, `cities`, and `provinces` for report data.
- Complaint media files are stored on disk under `uploads/<tracking id>/`;
  `complaint_attachments` stores only metadata and the relative path. There is
  no BLOB column and no cloud storage.
- Attachment paths are always resolved inside the `uploads/` directory before
  any file is opened; database values are never treated as arbitrary paths.
- Email uses the existing `citizens.email` and `admins.email` columns; there are
  no email-specific tables.
- Admin new-complaint alerts are routed using `admins.role`, `admins.dept_id`,
  and `admins.email`; `departments.contact_email` is **not** used for alerts.
- `database_setup.sql` seeds four admin accounts. The tested database has seven
  admins (one super admin + six department officers) after the manual
  `admin_email_test_setup.sql` test setup was executed.

### Views

| View | Purpose |
|---|---|
| `vw_citizen_complaint_summary` | Per-citizen counts: total, pending, in progress, resolved, rejected, last complaint date. |
| `vw_complaint_details` | Flattened 4-table JOIN used by `ComplaintDAO` and `ReportDAO` (complaint + citizen + category + department + assigned admin). |

---

## 4. Database rules, constraints and triggers

### Constraints / rules
- `citizens.cnic` is unique and must match `^[0-9]{13}$`.
- `citizens.email` and `admins.username` / `admins.email` are unique.
- Complaint status is restricted to the ENUM values above.
- Admin role is restricted to `SUPER_ADMIN` / `DEPT_OFFICER`; officers require a department.
- Foreign keys use `ON DELETE RESTRICT` (no cascade wipe of government records).
- `citizens.is_active` implements soft delete.
- `complaints.updated_at` updates automatically on row update.

### Triggers (must be preserved)

| Trigger | Timing | Behaviour |
|---|---|---|
| `trg_complaint_after_insert` | AFTER INSERT on `complaints` | Writes the first history row: old status NULL, new status = `NEW.status`, changed_by NULL, remarks `'Complaint submitted'`. |
| `trg_complaint_before_update` | BEFORE UPDATE on `complaints` | Sets `resolved_at = NOW()` when status becomes `Resolved`; clears it when status leaves `Resolved`. |
| `trg_complaint_after_update` | AFTER UPDATE on `complaints` | When `OLD.status <> NEW.status`, writes a history row using session variable `@current_admin_id` and `NEW.admin_remarks`. |
| `trg_history_block_update` | BEFORE UPDATE on `complaint_status_history` | Raises SQLSTATE `45000`; audit log is append-only. |
| `trg_history_block_delete` | BEFORE DELETE on `complaint_status_history` | Raises SQLSTATE `45000`; audit log cannot be deleted. |

**Important:** notifications are **not** created by triggers. They are inserted
by Java DAO code inside the existing transactions. Do not move notification
creation into triggers (the submission flow uses a temporary tracking id on
insert, so a trigger would capture the wrong id).

**Email is not sent by triggers either.** `ComplaintDAO` sends email from Java
after the database transaction commits. Do not move email sending into triggers.

---

## 5. Completed In-App Notifications feature — **COMPLETED / RUNTIME-TESTED**

Status summary: source code is implemented, build artifacts are present, and
the runtime tests listed in section 8 have been confirmed by the user.

### 5.1 Database table and migration
- The `notifications` table is created by the additive `notifications.sql`
  migration. `database_setup.sql` currently does **not** create it.
- A fresh installation must run `database_setup.sql` first, then the additive
  migrations (`notifications.sql`, `complaint_attachments.sql`).
- `notifications.sql` uses `CREATE TABLE IF NOT EXISTS`, performs no
  `DROP`/`ALTER`/`DELETE`, and is safe to re-run.
- `citizen_id` and `complaint_id` FKs use `ON DELETE RESTRICT`; notifications
  are never automatically deleted.
- `complaint_id` is NULL for registration notifications.
- Supported ENUM values: `REGISTRATION`, `COMPLAINT_SUBMITTED`,
  `STATUS_CHANGED`, `RESOLVED`, `REJECTED`.

### 5.2 Java model and DAO
- `citizen.model.Notification` — POJO matching the table plus the five type
  constants.
- `citizen.dao.NotificationDAO`:
  - `static void insert(Connection con, int citizenId, Integer complaintId,
    String type, String title, String message)` — uses the caller's connection;
    never commits, rolls back, or closes it.
  - `List<Notification> getByCitizen(int citizenId)` — newest first, scoped.
  - `int getUnreadCount(int citizenId)` — unread rows for one citizen.
  - `boolean markRead(int notificationId, int citizenId)` — scoped by citizen.
  - `int markAllRead(int citizenId)` — scoped by citizen.
  - No delete methods.

### 5.3 Registration notifications
- `CitizenDAO.addCitizen(Citizen)` uses `RETURN_GENERATED_KEYS`, sets the new
  citizen id, then inserts a `REGISTRATION` welcome notification on the same
  `Connection`, before commit. This covers **both** self-registration
  (`CitizenRegisterFrame`) and admin-created citizens (`CitizenListPanel` →
  `CitizenFormDialog` → `CitizenDAO.addCitizen`).
- Registration UI still returns to `LoginFrame`; the welcome notification is
  visible after the first login.
- Registration does **not** send an email; registration notification is in-app
  only.

### 5.4 Complaint submission notifications
- `ComplaintDAO.submitComplaint(Complaint)` inserts a temporary tracking id,
  obtains the generated key, updates it to `CMP-YYYY-NNNNNN`, then inserts a
  `COMPLAINT_SUBMITTED` notification with the final tracking id and `newId`
  on the same connection, before commit.
- After commit, `ComplaintDAO` sends the citizen submission email and admin
  new-complaint alerts through `EmailService` (see section 6).

### 5.5 Status change notifications
- `ComplaintDAO.updateStatus(Admin, int, String, String)` locks the complaint
  row and reads `citizen_id` and `tracking_id`.
- After the status update and audit-row verification, it inserts exactly one
  notification when `oldStatus != newStatus`:
  - `Resolved` → `RESOLVED`
  - `Rejected` → `REJECTED`
  - anything else → `STATUS_CHANGED`
- Remark-only edits (same status) create no notification and no email.
- `Resolved`/`Rejected` do **not** also create a `STATUS_CHANGED` row.
- The notification insert uses the same connection and happens before commit.
- After commit, one citizen status email is sent when the status really changed
  (see section 6).

### 5.6 Notification panel and header bell
- `citizen.ui.NotificationPanel`:
  - Table columns: Type, Title, Message, Received, Status.
  - Buttons: **Refresh**, **Mark Read** (selected row), **Mark All Read**.
  - Opening the tab does **not** mark anything read.
  - Unread rows are highlighted/bold.
  - Double-click opens a read-only detail dialog.
  - All reads/marks are scoped to the logged-in `citizen.getId()`.
- `CitizenDashboardFrame`:
  - Keeps the **Notifications** tab.
  - Adds a **bell button + unread badge** in the header next to the clock and
    Logout.
  - Clicking the bell selects the Notifications tab.
  - Selecting the tab (bell or manual) reloads the full list.
  - Badge shows the unread count, hidden at 0, `99+` above 99.

### 5.7 Unread counter and 30-second polling
- `CitizenDashboardFrame.updateUnreadBadge()` calls
  `NotificationDAO.getUnreadCount(citizen.getId())` and updates the badge only
  (never reloads the full list).
- Badge is refreshed:
  - when the dashboard opens,
  - every 30 seconds via `javax.swing.Timer` (EDT),
  - after Mark Read / Mark All Read (via the panel callback),
  - after submitting a complaint.
- The full notification list is refreshed only on tab open, manual Refresh,
  and after a successful complaint submission.
- The timer is `javax.swing.Timer` (EDT). No background threads query the
  shared JDBC connection.
- `dispose()` stops the timer; logout and confirmed exit also stop it.

### 5.8 Transaction/atomicity notes
- All notification inserts use the existing DAO transaction connection.
- A notification insert failure rolls back the parent registration /
  complaint submission / status change (approved design).
- Existing complaint-history triggers and transaction behaviour are unchanged.
- Email is sent after commit and is failure-isolated; see section 6.4.

---

## 6. Completed Email Notifications feature — **COMPLETED / RUNTIME-TESTED (tested events only)**

Status summary: source code is implemented, build artifacts include
`EmailService`, and the citizen/admin email events listed in section 8 have been
confirmed by the user. The four department routes listed there have not been
individually tested.

### 6.1 Configuration and transport
- Gmail SMTP: `smtp.gmail.com`, port `587`, STARTTLS.
- JavaMail `1.6.2` and Java Activation `1.2.0` are in `lib/` and on the project
  classpath.
- Dedicated `citizen.util.EmailService`.
- Credentials are external and never hard-coded:
  - `mail.properties` (git-ignored), or
  - `IDENTIX_MAIL_*` environment variables.
- `-Didentix.mail.config=/path/to/mail.properties` and classpath
  `/mail.properties` lookup are also supported.
- `mail.properties.example` contains placeholders only.
- `mail.enabled=false` is the safe default when credentials are not configured.
- Sending is asynchronous on a single daemon worker thread. It never runs on the
  EDT and never uses the shared JDBC connection.

### 6.2 Citizen email events
- Complaint submitted: confirmation email with tracking id, subject, category,
  department, and `Pending` status.
- One email per real status change:
  - `In Progress` uses the generic status-update template.
  - `Resolved` uses the dedicated resolved template.
  - `Rejected` uses the dedicated rejected template.
- Remark-only edits (same status) send no email.
- Registration email is **not** implemented; registration notification remains
  in-app only.

### 6.3 Admin new-complaint alerts
- Recipients: every active `SUPER_ADMIN` plus the active `DEPT_OFFICER`(s) that
  own the complaint category's department.
- Routing uses `admins.email`, `admins.role`, and `admins.dept_id`. It does not
  use `departments.contact_email`.
- Alerts are sent for new complaints; status changes do not send admin alerts.
- Admin login remains username-based; email is used for alerts.
- Tested routing: **Water Supply** and **Electricity**.
- Not individually tested: **Gas**, **Sanitation**, **Roads & Infrastructure**,
  and **General Administration**.

### 6.4 Transaction and failure semantics
- Email context is read on the DAO transaction connection before commit, so the
  shared connection is never reused from the background mail worker.
- Sending happens after commit.
- Email failures are logged and swallowed. They never roll back a committed
  complaint or status change.
- Email is never sent from a database trigger.
- There is no durable retry queue; delivery is best-effort.
- Configuration is cached at startup; restart the application after editing
  `mail.properties`.

### 6.5 Admin test configuration
- `admin_email_test_setup.sql` is a separate, manually executed test setup
  script. It is **not** part of the normal fresh-install process.
- It is safe to re-run: existing accounts receive email-only updates, and
  missing officers are inserted only when both username and email are absent.
- Run the V0 preflight first; stop immediately if V0 returns any rows.
- The script updates email aliases for existing accounts and inserts only the
  missing officers. It does not change existing IDs, roles, departments,
  passwords, salts, or `is_active` values.
- The tested configuration has **seven active admin accounts**: one Super Admin
  and six Department Officers, one per department.
- Verification queries **V1–V5 passed**:
  - seven admin accounts exist and are active;
  - all seven email aliases match their intended accounts;
  - six departments each have one Department Officer;
  - new officer password hashes match the existing Java login algorithm;
  - all three new salts are distinct;
  - no duplicate accounts were found.
- Test accounts use Gmail plus-address aliases. Never document actual passwords,
  App Passwords, salts, or password hashes.

---

## 7. Completed PDF Department-wise Complaint Reports feature — **COMPLETED / IMPLEMENTED / RUNTIME-TESTED**

Status summary: source code is implemented, PDFBox and DejaVu resources are
configured, the final Feature 3 Ant build and standalone tests passed, and the
application tests listed in section 8 have been confirmed by the user. Reports
are generated locally; no report data is written to the database.

### 7.1 Implementation classes and configuration
- Model: `citizen.model.Department`, `citizen.model.ComplaintReportRow`.
- DAO: `citizen.dao.ReportDAO`.
- Utility: `citizen.util.ComplaintReportPdfGenerator`.
- UI: `citizen.ui.AdminReportsPanel`; `AdminMainFrame` includes the `Reports` tab.
- Dependencies: PDFBox `3.0.8`, PDFBox IO `3.0.8`, FontBox `3.0.8`, Commons
  Logging `1.4.0`.
- The jars are in `lib/`, on the Ant `javac.classpath`, and listed in the
  runtime `manifest.mf` `Class-Path`.
- Font resources: `src/citizen/resources/fonts/DejaVuSans.ttf`,
  `DejaVuSans-Bold.ttf`, and `DejaVu-LICENSE.txt`; fonts are loaded from the
  classpath and copied into `build/classes` by the Ant build.
- No database schema, tables, views, or triggers were added or changed for this
  feature.

### 7.2 Access control and data scope
- `SUPER_ADMIN` can generate a report for any department.
- `DEPT_OFFICER` can generate a report only for their assigned department.
- Access is enforced in `ReportDAO`, not only in the UI.
  `ReportDAO.getAvailableDepartments` scopes an officer's selector to their own
  department, and `getDepartmentReport` rejects a mismatched department before
  preparing or executing the report query.
- Report SQL is parameterized. `ReportDAO` uses the shared connection but does
  not close it.
- Reports include all complaints for the selected department, regardless of
  status.
- Ordering is newest first: `submitted_at DESC, tracking_id DESC`.
- Report scope is department-wide with per-complaint detail; date-range filters
  and summary totals are not part of the current implementation.

### 7.3 Report contents
- Citizen/contact fields: name, CNIC, email, phone, address, city, province.
- Complaint fields: tracking ID, category, subject, full description, status,
  assigned officer, admin remarks, submitted date, last-updated date, resolved
  date.
- Missing or blank fields display `Not recorded`.
- The generated reports included the expected statuses, citizen details,
  complaint descriptions, assigned officers, remarks, and dates; newest-first
  ordering was verified.

### 7.4 PDF layout, fonts and text policy
- A4 portrait layout with multi-page support.
- Long text wraps using measured widths; it is not truncated.
- Page numbering uses `Page X of Y` on every page.
- Fonts are embedded DejaVu Sans regular/bold loaded from project resources.
- The approved text scope allows Latin letters, ASCII digits, whitespace,
  standard ASCII punctuation, common Latin punctuation, and combining marks.
  Non-Latin letters (including Arabic/Urdu, Greek, and Cyrillic), emoji, and
  other unsupported symbols are rejected before rendering.
- `PDFont.encode()` also validates font glyph coverage. Errors report the
  Unicode code point, field, and tracking ID where available; characters are
  never silently substituted.
- Complaint headings reserve `COMPLAINT_HEADER_KEEP_WITH_NEXT = 84f` so a
  heading stays with its first section heading and `Name:` field.
- Complaint details may continue onto a following page when necessary. This
  remaining page-flow behaviour has been accepted; it is not an unresolved
  defect.

### 7.5 Local saving, overwrite protection and security
- PDFs are generated and saved locally through `JFileChooser`.
- Default filename:
  `IDENTIX_<Department>_Complaints_<yyyyMMdd_HHmmss>.pdf`. Department names are
  sanitized by replacing `[^A-Za-z0-9._-]+` with `_`.
- Existing destination files are protected unless the user explicitly confirms
  overwrite.
- Generation writes to a temporary file in the destination directory and moves
  it into place only after successful generation; temporary files are deleted on
  failure.
- The DAO report query runs before the PDF `SwingWorker`. The background
  PDF-generation worker does not use the shared JDBC connection.
- No report data is written to the database.
- PDF exports contain personal information and must be stored securely;
  generated PDFs should not be committed to the repository.

---

## 7A. Completed Local Complaint Image & Video Attachments feature — **RUNTIME-TESTED (functional; owner-confirmed)**

Status summary: the source is implemented and the project compiles. The project
owner has functionally tested the attachment flow; detailed per-case results for
every limit, corrupt-file, rollback and authorization scenario were not
individually recorded (see sections 7A.8 and 8).

### 7A.1 Approved formats and limits
- Images: **JPG, JPEG, PNG**, maximum **5 MB per image**.
- Videos: **MP4 only**, maximum **25 MB per video**.
- Maximum **5 attachments** per complaint.
- Maximum **50 MB combined** per complaint.
- Sizes use 1024-byte MB units. No other formats are accepted in this version.

### 7A.2 Local storage approach
- Selected files are **copied**, never moved or deleted. The citizen's
  originals remain untouched.
- Files are stored on the same computer as the application, under the
  application working directory:
  `uploads/<tracking id>/attachment_01.jpg`, `attachment_02.mp4`, ...
- Generated stored names are unique; a numeric suffix is added if a name
  already exists.
- MySQL stores only metadata and a **relative** path
  (`uploads/CMP-2026-000021/attachment_01.jpg`). No binary media is stored in
  MySQL.
- `uploads/` is git-ignored and must never be committed. It contains personal
  evidence and must be stored securely.
- No cloud storage, OAuth, backend server, or new media library is used.

### 7A.3 Database table and migration
- New table `complaint_attachments` created by the additive, re-runnable
  `complaint_attachments.sql` migration. It does not alter any existing table,
  view, or trigger.
- Columns: `attachment_id`, `complaint_id`, `file_name`, `file_path`
  (relative, UNIQUE), `file_type` ENUM(`IMAGE`,`VIDEO`), `file_size` (bytes),
  `uploaded_at`.
- FK `complaint_id` → `complaints(id)` `ON DELETE RESTRICT ON UPDATE CASCADE`;
  `CHECK (file_size > 0)`.
- Fresh install order: `database_setup.sql` → `notifications.sql` →
  `complaint_attachments.sql`. Existing databases run only the additive
  migrations.
- `database_setup.sql` still does not create `notifications` or
  `complaint_attachments`.

### 7A.4 Submission flow and transaction semantics
- `ComplaintDAO.submitComplaint(Complaint, List<File>)` keeps the existing
  transaction and single-argument method:
  1. complaint insert with a temporary tracking id;
  2. final tracking id assigned;
  3. files copied into `uploads/<tracking id>/` (only when files were selected);
  4. `AttachmentDAO.insertBatch` writes metadata on the **same** connection;
  5. submission notification and email context as before;
  6. commit, then the existing post-commit emails.
- On a failure before `commit()` is attempted, the transaction rolls back and
  only the files copied by this submission are deleted; the tracking-ID folder
  is removed only when it becomes empty. A committed complaint therefore never
  has missing attachment rows, and a failed complaint leaves no files owned by
  that attempt.
- If `commit()` itself throws, the database outcome is unknown. The code
  attempts rollback but **preserves** the copied files and propagates the
  original exception, rather than risking deletion of files referenced by a
  possibly committed row.
- Attachments are copied into a newly created folder. A pre-existing
  `uploads/<tracking id>/` folder is never reused, overwritten, or deleted; the
  submission fails safely instead.
- A hard process/OS crash between folder creation and commit can still leave an
  orphan folder; there is no durable journal or startup sweep (section 13).
- When no files are selected, behaviour is unchanged.
- `AttachmentDAO.insertBatch` never commits, rolls back, or closes the shared
  JDBC connection.

### 7A.5 Citizen UI
- The existing Submit Complaint tab keeps its form and adds an optional
  **Attachments** section: Add Images / Videos (`JFileChooser`, multi-select),
  Remove Selected, and a filename/type/size table with a count and size
  summary.
- Limits are enforced when files are added and again when copied. Original
  files are never modified.
- The form is wrapped in a scroll pane so the added section still fits smaller
  windows. The dashboard is otherwise unchanged.

### 7A.6 Admin review
- The existing **View Detail** dialog gains an Attachments section listing
  filename, type, size, and upload time.
- JPG/JPEG/PNG preview inside a Swing `JDialog` using `ImageIO` and scaled
  display.
- MP4 opens through `Desktop.open` with the system default player. No video
  library was added.
- Missing, unreadable, or invalid-path files produce a clear message instead of
  crashing or opening an arbitrary path.
- `AttachmentDAO.getForComplaint` verifies the complaint department before
  reading attachments; super admins may read any complaint, officers only their
  own department.

### 7A.7 Validation and failure handling
- Extension whitelist plus a basic header signature check (JPEG, PNG, MP4
  `ftyp`). This confirms the file looks like the declared format; it does not
  prove the whole video/image is valid or playable.
- Also checked: readable regular file, non-empty, per-file size, five-file
  count, 50 MB combined size, duplicate original filenames, and the same source
  file selected twice.
- Stored paths are resolved relative to the working directory and must
  normalize inside `uploads/`; absolute paths and `..` escapes are rejected.
- `uploads/` is created on demand and must be writable; failure is reported.
- Pre-commit failures delete only files copied by this submission and remove the
  folder only if it is empty. A commit exception preserves the files because the
  commit outcome is unknown. A hard process/OS crash between folder creation and
  commit can still leave an orphan folder; there is no durable journal or
  startup sweep (see section 13).

### 7A.8 Testing status
The project owner has confirmed **functional** runtime testing of the attachment
feature (submission, local storage, and administrator review). Detailed
per-case results were not individually recorded for every limit, corrupt or
mismatched file, duplicate name, rollback path, missing-file case, and officer
department-isolation check. Do not claim exhaustive edge-case or bypass testing.
The attachment module is part of the current 35-file Ant build; see section 8.

---

## 8. Actual testing results

Runtime tests confirmed by the user:

### In-app notifications
- Registration welcome notification.
- Complaint submission notification.
- In Progress, Resolved, and Rejected notifications.
- Mark Read and Mark All Read.
- Notification persistence after application restart.
- Separation of notifications between different citizen accounts.
- Header unread counter and notification panel.

### Citizen email
All four tested citizen email events passed:
- Complaint submitted.
- Status changed to In Progress.
- Complaint Resolved.
- Complaint Rejected.

### Admin new-complaint alerts
- Super Admin receives new-complaint alerts.
- The relevant Department Officer receives alerts for their department.
- **Electricity** routing passed.
- **Water Supply** routing passed.
- **Gas**, **Sanitation**, **Roads & Infrastructure**, and **General
  Administration** routing have **not** been individually tested.

### Admin database setup
- V1–V5 verification queries passed.
- Seven admin accounts exist and are active.
- All seven email aliases match their intended accounts.
- Six departments each have one Department Officer.
- New officer password hashes match the existing Java login algorithm.
- All three new salts are distinct.
- No duplicate accounts were found.

### PDF department-wise reports
- **Ant build after the final pagination fix:** `BUILD SUCCESSFUL`; 32 source
  files compiled **at that point in time** (the current tree has 35 — see the
  Build note in section 8); only the existing Java 11 module-location warning
  appeared.
- **Standalone PDF tests after the final pagination fix:**
  - `smoke_pdf`: PASS, 20 pages.
  - Long-text wrapping: PASS; start, middle, and end sentinels all rendered.
  - Page numbering: PASS on all 20 pages.
  - Complaint heading keep-with-next check: PASS.
  - No complaint heading was left without its first section heading and `Name:`
    field.
  - `TESTS_OK`.
- **Additional standalone safety tests:**
  - Arabic, Greek, Cyrillic, and emoji characters rejected by the supported
    script policy.
  - A missing font glyph was rejected.
  - No-overwrite behaviour passed.
  - Existing destination remained unchanged after generation failure.
  - Confirmed overwrite passed.
  - Temporary-file cleanup after failure passed.
- **Application tests — Super Admin:**
  - Water Supply: 3 complaints, 2 pages; regenerated after the final pagination
    fix.
  - Sanitation: 1 complaint, 1 page; generated after the final pagination fix.
  - Roads & Infrastructure: 2 complaints, 1 page; generated after the final
    pagination fix.
  - Electricity: 6 complaints, 3 pages; successfully generated during earlier
    application testing, before the final pagination refinement.
- **Application tests — Department Officer:**
  - Water Supply Officer successfully generated the Water Supply report for
    their own department: 3 complaints, 2 pages. This was tested before the final
    pagination refinement.
- **Code review:**
  - `ReportDAO` was reviewed in Plan mode.
  - The officer's department mismatch is rejected before report SQL is prepared
    or executed.
  - A direct unauthorized-department runtime bypass test was **not** performed.
- **Report contents:**
  - The generated reports included the expected complaint statuses, citizen
    details, complaint descriptions, assigned officers, remarks, and dates.
  - Newest-first ordering was verified.
  - No database or SQL changes were made for Feature 3.
  - No SQL was executed and no MySQL connection was made during the final PDF
    implementation and pagination verification.
- Not every application test was repeated after the final pagination fix; the
  post-fix application checks are the Water Supply, Sanitation, and Roads &
  Infrastructure reports listed above.

### Complaint attachments
- **Functionally tested by the project owner**: attachment submission and local
  storage, administrator attachment listing, in-app JPG/JPEG/PNG preview, and
  MP4 opening with the system default player.
- Not individually recorded: every size/count limit, corrupt or mismatched file,
  duplicate filename, missing-file case, rollback path, and officer
  department-isolation/bypass check. Do not claim exhaustive edge-case testing.

### Not individually tested / not implemented
- Gas, Sanitation, Roads & Infrastructure, and General Administration admin
  alert routes (four of six).
- Registration email delivery (not implemented; registration notification is
  in-app only).
- Email retry/durability beyond the current best-effort failure isolation.
- A direct unauthorized-department runtime bypass test for PDF reports.
- Exhaustive attachment limit, corrupt-file, duplicate-name, rollback and
  department-isolation edge cases (functional testing was confirmed; per-case
  results were not recorded).
- Java 11 runtime execution (the build was verified with JDK 26.0.1 targeting
  Java 11).

### Build note
- The current source tree contains **35 Java source files**.
- `build/classes` contains `EmailService`, the Feature 3 report classes, the
  Feature 4 attachment classes (`ComplaintAttachment`, `AttachmentDAO`,
  `AttachmentService`), and the copied DejaVu font resources.
- `ant clean compile` succeeded with all 35 sources and only the existing Java 11
  module-location warning. The toolchain was the NetBeans-bundled **JDK 26.0.1**
  with source/target 11.
- All four features are owner-confirmed functional; detailed coverage is
  recorded in sections 7A.8 and 8.

---

## 9. Current development status

### Completed (implemented in source)
- Admin and citizen login with salted password hashing.
- Citizen self-registration and admin citizen management (add/edit/deactivate).
- Citizen dashboard: profile view/edit, password change, complaint submission,
  complaint list, tracking, status history.
- Admin dashboard: citizen list/search, complaint list/detail, department
  scoping, status updates with remarks, statistics.
- Complaint history triggers, views, and report queries.
- PDF department-wise complaint reports: `ReportDAO`, `Department`,
  `ComplaintReportRow`, `ComplaintReportPdfGenerator`, `AdminReportsPanel`, and
  the `Reports` tab; role-scoped access, A4 multi-page output, embedded DejaVu
  fonts, local save and overwrite protection — runtime-tested.
- In-app notification table, migration, model, DAO, panel, header bell, unread
  badge, and 30-second EDT polling — runtime-tested.
- Email notifications for citizen complaint submission and status changes.
- Admin new-complaint email alerts to active super admins and the relevant
  department officer(s).
- Gmail SMTP integration with JavaMail/Activation, asynchronous sending,
  post-commit delivery, and failure isolation.
- Seven-admin test configuration with V1–V5 verification passed.
- Local complaint image/video attachments: `complaint_attachments` migration,
  `ComplaintAttachment`, `AttachmentDAO`, `AttachmentService`, citizen
  attachment picker, admin attachment list/preview/open — implemented, compiled,
  and functionally tested (owner-confirmed).

### Pending / not verified
- Exhaustive attachment edge-case, limit, rollback and department-isolation
  tests are not individually documented (functional testing was confirmed; see
  sections 7A.8 and 8).
- Java 11 runtime execution has not been separately verified; the build was
  verified with JDK 26.0.1 targeting Java 11.
- Individual admin alert routing for Gas, Sanitation, Roads & Infrastructure,
  and General Administration.
- Registration welcome email implemented. Runtime test passed with email enabled.
  Runtime test passed with email disabled. Registration email applies only to
  citizen self-registration.
- `database_setup.sql` currently does not create the `notifications` or
  `complaint_attachments` tables; fresh installs must run both additive
  migrations after it.
- Documentation drift: the header comment in `database_setup.sql` claims it
  drops/recreates the database, but the script contains no `DROP` statement. It
  also predates the notifications, email, PDF report, and attachment features.
- A direct unauthorized-department runtime bypass test for PDF reports was not
  performed; `ReportDAO` enforcement was confirmed by code review.
- A runtime unauthorized-department attachment bypass test was not performed;
  functional attachment review was confirmed, while `AttachmentDAO` enforcement
  was confirmed by code review.

### Not started
- Web version.

### Known behaviour details
- Complaint attachments are optional and stored locally under
  `uploads/<tracking id>/`; the originals are copied, never moved.
- Attachment files are never auto-deleted with the complaint; like complaints,
  they are retained. Pre-commit failures remove only the files copied by that
  submission (and the folder only if empty); a commit exception preserves the
  files because the outcome is unknown. A hard crash may leave an orphan folder.
- Citizens currently attach files but cannot browse attachments back; admin
  review is the only attachment viewer.
- `uploads/` is git-ignored and must be stored securely.
- `sample_data.sql` inserts citizens/complaints directly with SQL and bypasses
  the DAOs, so seeded demo rows do **not** get welcome/submission notifications
  or emails.
- Notifications are permanent and are never auto-deleted.
- There is no real-time push; citizens see new notifications on the next
  refresh, tab open, 30-second badge poll, or next login (list itself is not
  polled).
- Email delivery is best-effort and asynchronous; failures are logged and
  swallowed after the database commit.
- Registration welcome email is sent after citizen self-registration (in-app
  notification + email). Admin-created citizen accounts do not receive this
  welcome email.
- Admin email alerts are for new complaints only.
- Email configuration is loaded at startup; restart after changing
  `mail.properties`.
- PDF report access is enforced in `ReportDAO`; the UI department lock is not the
  only control.
- PDF reports are written locally and contain personal information; they are not
  written to the database and should be stored securely.

---

## 10. Planned future features

### 10.1 Media attachments — **COMPLETED (local storage)**
- Local attachments are implemented and functionally tested (section 7A).
  Files are copied under `uploads/<tracking id>/` and their metadata is stored
  in `complaint_attachments`.
- No cloud service, OAuth setup, or external storage API is used.
- Remaining attachment work is optional hardening (orphan cleanup and citizen
  viewing), not core implementation.

### 10.2 Web version (last) — **PLANNED**
- Last planned feature. Desktop Swing app remains the primary implementation.
- Needs a web framework decision and a plan for reusing DAO/business logic.

---

## 11. Technology and free-tool preferences

### Current, actual stack
- Java 11 source/target, Java Swing, JDBC, MySQL 8.
- Built with the NetBeans-bundled JDK 26.0.1 toolchain; a Java 11 runtime has
  not been separately verified.
- Apache Ant / NetBeans project.
- MySQL Workbench.
- MySQL Connector/J `9.3.0` is present in `lib/` and referenced by
  `nbproject/project.properties` and `manifest.mf`.
- JavaMail `1.6.2` + Java Activation `1.2.0` for Gmail SMTP email.
- PDFBox `3.0.8` + PDFBox IO `3.0.8` + FontBox `3.0.8` + Commons Logging
  `1.4.0` for PDF reports; embedded DejaVu Sans fonts.
- Apache PDFBox is the resolved PDF library; OpenPDF is not used.
- Complaint attachments are copied to the local `uploads/` folder and their
  metadata is stored in MySQL. Preview/open uses only the JDK (`ImageIO`,
  `Desktop`); no image/video library and no cloud service.

### Preferences for future work
- Prefer **free / open-source** tools and libraries.
- Keep the existing Java + Swing + MySQL + JDBC architecture unless a feature
  requires otherwise.
- Avoid paid services or paid APIs.
- Additional attachment libraries (resolved — none needed): the JDK already
  covers validation, copy, image preview, and opening the system player.
- The web version should use a free/open-source Java web stack.

---

## 12. Development rules and database safety

### Database safety
1. **Never run `database_setup.sql` against a database with real data.** It is a
   fresh-install script: it issues `CREATE DATABASE` and fails if
   `citizen_management` already exists. It contains **no `DROP` statement**,
   despite its stale header comment.
2. For existing databases, run only the additive `notifications.sql` and
   `complaint_attachments.sql` migrations (plus any not yet applied).
3. For fresh installations, run `database_setup.sql` first, then
   `notifications.sql`, then `complaint_attachments.sql` (because
   `database_setup.sql` creates neither migration table).
4. Do not run `DROP`, `TRUNCATE`, or `DELETE` against the live database.
5. Do not modify or remove the five existing complaint/history triggers.
6. Do not change existing transaction semantics except for approved
   notification inserts.
7. Preserve `complaint_status_history` as append-only.
8. Keep `notifications` permanent; do not add automatic deletion.
9. `citizen_id` and `complaint_id` FKs on `notifications` must stay
   `ON DELETE RESTRICT`.
10. Run `admin_email_test_setup.sql` only on a test database. It is not part of
    the normal fresh-install process; run its V0 preflight first and stop if V0
    returns any rows.

### Secrets
11. Never read, expose, or commit `db.properties` contents.
12. Never put real credentials, passwords, API keys, App Passwords, or OAuth
    tokens in source, logs, commit messages, or `AGENTS.md`.
13. Keep `db.properties.example` free of real credentials (placeholders only).
14. `db.properties` is git-ignored; environment variables `IDENTIX_DB_*` are
    supported as an alternative.
15. Never read, expose, or commit `mail.properties` contents.
16. Never document or expose an actual Gmail password or App Password.
17. Keep `mail.properties.example` free of real credentials (placeholders only).
18. `mail.properties` is git-ignored; environment variables `IDENTIX_MAIL_*`
    are supported as an alternative.
19. Do not record salts, password hashes, or credential values in this file or
    in commit messages.

### Java / application rules
20. Preserve **Java 11 compatibility** (no APIs newer than Java 11).
21. Respect the shared static JDBC connection in `DatabaseManager`: never close
    it from helper methods; `NotificationDAO.insert` must only close its
    prepared statement.
22. Keep notification inserts inside the existing DAO transactions and use the
    same `Connection`.
23. Send email only after the database transaction commits. Email must be
    asynchronous and must never run on the EDT or reuse the shared JDBC
    connection.
24. Email failures must never roll back a committed complaint or status change.
25. Do not move notification creation or email sending into triggers.
26. Keep all citizen data access scoped by the logged-in citizen's id.
27. Keep Swing UI work and timers on the EDT; do not introduce concurrent
    background queries on the shared JDBC connection.
28. Keep the existing visual design and use `AppTheme` for new UI.
29. Do not modify unrelated files; keep changes focused on the approved task.
30. Compile with the existing Ant configuration after changes.
31. Distinguish clearly between completed and planned work in code, docs, and
    reports; do not mark unverified features as complete.
32. Update this `AGENTS.md` when a feature moves from planned to completed, and
    move resolved items out of the unresolved list.
33. Complaint attachments are stored on the local file system only. Do not add
    cloud storage, OAuth, or a backend server for them.
34. Copy selected media; never move or delete the citizen's original files.
35. Store only metadata and relative paths in `complaint_attachments`; never
    store image/video binary data in MySQL.
36. Enforce JPG/JPEG/PNG (5 MB), MP4 (25 MB), five files, and 50 MB combined in
    both the UI and `AttachmentService`.
37. Every stored path must resolve inside `uploads/` before a file is opened;
    never pass a database path directly to `Desktop` or `ImageIO`.
38. Keep attachment metadata inserts inside the existing complaint transaction
    and on the same connection. Do not move file copying or metadata into
    triggers.
39. Keep `uploads/` out of version control; it contains citizens' personal
    evidence.

### Documentation and diagram rules
40. Keep every `docs/diagrams/*.mmd` file byte-identical to its embedded Mermaid
    block in `README.md` and `docs/IDENTIX_PRD.md`.
41. Treat the current source and SQL as authoritative over older presentation
    claims; do not copy unverified technical claims or database counts.
42. Documentation may show only the documented placeholder-local example
    settings (`localhost`, `3306`, `citizen_management`, `root`, and the example
    password shown in `README.md`), clearly labelled as values each user must
    replace. Never add a real `db.properties` or `mail.properties` value.
43. Do not add generated PDFs, complaint media, personal email addresses, or
    test-account secrets to documentation.

### Build notes (current machine, environment-specific)
- `nbproject/private/private.properties` is present in this checkout and points
  to NetBeans user properties and MySQL Connector/J paths.
- All seven runtime JARs are present in `lib/`, on the Ant `javac.classpath`,
  and in the `manifest.mf` runtime `Class-Path`: Connector/J, JavaMail,
  Activation, PDFBox, PDFBox IO, FontBox, and Commons Logging.
- Build toolchain: NetBeans-bundled **JDK 26.0.1**, compiling with
  `javac.source=11` / `javac.target=11`. A Java 11 runtime has not been
  separately verified.
- `ant clean compile` succeeded with all **35** sources and only the Java 11
  module-location warning. No source file used APIs newer than Java 11.
- DejaVu font resources are under `src/citizen/resources/fonts/` and are copied
  into `build/classes` by the Ant build.
- Working command used previously:
  - Ant: `C:\IDEs\Apache NetBeans\extide\ant`
  - JDK: `C:\IDEs\Apache NetBeans\jdk`
  - Pass `-Ddist.javadoc.dir=dist/javadoc` to the Ant invocation.
- `ant compile` may refresh the generated `build/` directory (expected).
- Main class: `citizen.ui.MainFrame`.
- Current source tree: **35 Java source files**.
- See section 8 for the recorded build and verification results.

---

## 13. Unresolved decisions

These are **not** implemented and require an explicit decision:

1. **Attachment orphan cleanup** — pre-commit failures delete only the files
   copied by that submission and remove the folder only if it is empty, and a
   `commit()` exception preserves the files because the outcome is unknown. A
   hard process/OS crash between folder creation and commit can still leave
   `uploads/<tracking id>/`. Decide whether an optional startup sweep or manual
   cleanup procedure is needed.
2. **Citizen attachment viewing** — the current UI lets citizens attach files
   and lets admins review them; citizens do not yet see their own attachments
   in My Complaints. Decide whether to add that view.
3. **Web framework** — Spring Boot vs plain servlet/JSP vs another free stack,
   and how much DAO/business logic can be reused.
4. **Real-time notifications** — keep 30-second polling or add push/WebSocket
   (web phase).
5. **Manual purge policy** — notifications are never auto-deleted, but a
   manual/admin purge policy is undefined.
6. **Demo notifications** — whether `sample_data.sql` should seed
   notifications (currently it does not, because it bypasses the DAOs).
7. **Registration email** — whether to add an email alongside the existing
   in-app registration notification.
8. **Email retry/monitoring** — whether best-effort logging is sufficient or a
   durable retry/queue and monitoring should be added.
9. **Schema alignment** — whether to add the `notifications` and
   `complaint_attachments` tables to `database_setup.sql` so fresh installs no
   longer require separate migration steps.
10. **Documentation refresh** — the header comment in `database_setup.sql`
    still claims it drops and recreates the database (it does not) and predates
    the notifications, email, PDF report, and attachment features.

---

## 14. Quick start for a new session

1. Read this file and `README.md`.
2. Do not open or print `db.properties` or `mail.properties`.
3. For a fresh database: run `database_setup.sql` first (it creates the
   database and fails if it already exists; it contains no `DROP`), then
   `notifications.sql`, then `complaint_attachments.sql`. For an existing
   database: run the additive migrations only.
4. For email, copy `mail.properties.example` to `mail.properties`, configure a
   Gmail address and App Password, set `mail.enabled=true`, and restart the
   application. Never commit `mail.properties`.
5. Ensure MySQL Connector/J, JavaMail/Activation, and PDFBox/PDFBox IO/FontBox/
   Commons Logging jars are on the project classpath (see `lib/` and
   `nbproject`). Attachment code needs no extra jars.
6. Compile with Ant (see build notes). Fix only errors related to your change.
7. Run `citizen.ui.MainFrame`. The working directory must be the project folder
   so `uploads/` is created/paths resolve there.
8. Before changing PDF report code, re-read:
   - `src/citizen/dao/ReportDAO.java`
   - `src/citizen/util/ComplaintReportPdfGenerator.java`
   - `src/citizen/ui/AdminReportsPanel.java`
   - `src/citizen/model/ComplaintReportRow.java`
9. Before changing notification or email code, re-read:
   - `src/citizen/model/Notification.java`
   - `src/citizen/dao/NotificationDAO.java`
   - `src/citizen/dao/CitizenDAO.java` (`addCitizen`, `getEmailById`)
   - `src/citizen/dao/ComplaintDAO.java` (`submitComplaint`, `updateStatus`)
   - `src/citizen/dao/AdminDAO.java` (`getAlertRecipients`)
   - `src/citizen/util/EmailService.java`
   - `src/citizen/ui/NotificationPanel.java`
   - `src/citizen/ui/CitizenDashboardFrame.java`
10. After any database change, update `notifications.sql` as appropriate. Note
    that `database_setup.sql` currently lacks the notifications table; align it
    only as a separately approved change.
11. Run `admin_email_test_setup.sql` only on a test database, after its V0
    preflight, and never on production data.
12. Record new verified test results here; do not claim unverified behaviour.
13. PDF report exports contain personal information; store them securely and do
    not commit generated PDFs to the repository.
14. Before changing attachment code, re-read:
    - `src/citizen/model/ComplaintAttachment.java`
    - `src/citizen/dao/AttachmentDAO.java`
    - `src/citizen/util/AttachmentService.java`
    - `src/citizen/dao/ComplaintDAO.java` (`submitComplaint` overload)
    - `src/citizen/ui/CitizenDashboardFrame.java` (attachment section)
    - `src/citizen/ui/AdminComplaintsPanel.java` (attachment table/preview)
15. `uploads/` contains citizens' personal media: keep it out of version
    control and do not publish generated folders.
16. When changing schema, transactions, DAO authorization, or diagrams, update
    `docs/IDENTIX_PRD.md` and the affected `docs/diagrams/*.mmd` sources, then
    re-synchronize the embedded Mermaid blocks.
