package citizen.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

/**
 * Sends transactional email for IDENTIX over Gmail SMTP (STARTTLS).
 *
 * Design rules:
 *  - Credentials are never hard-coded. They are read from mail.properties
 *    (see mail.properties.example). Lookup order:
 *      1. file given with  -Didentix.mail.config=/path/to/mail.properties
 *      2. ./mail.properties   (project folder - NetBeans working directory)
 *      3. mail.properties on the classpath
 *      4. environment variables IDENTIX_MAIL_*
 *  - Sending happens on a single daemon worker thread, never on the EDT and
 *    never on the shared JDBC connection.
 *  - Every failure is logged and swallowed: email must never undo a committed
 *    complaint or status change.
 *  - When mail.enabled is false (the safe default) every call is a no-op.
 */
public final class EmailService {

    private static final Logger LOG = Logger.getLogger(EmailService.class.getName());
    private static final Properties CONFIG = loadConfig();

    private static final ExecutorService WORKER =
            Executors.newSingleThreadExecutor(new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "identix-email");
                    t.setDaemon(true);
                    return t;
                }
            });

    private EmailService() { }

    // ── Configuration ────────────────────────────────────────────────────────
    private static Properties loadConfig() {
        Properties p = new Properties();
        String custom = System.getProperty("identix.mail.config");
        File[] candidates = {
            custom != null ? new File(custom) : null,
            new File("mail.properties")
        };
        for (File f : candidates) {
            if (f != null && f.isFile()) {
                try (InputStream in = new FileInputStream(f)) {
                    p.load(in);
                    return p;
                } catch (IOException ignored) { }
            }
        }
        try (InputStream in = EmailService.class.getResourceAsStream("/mail.properties")) {
            if (in != null) { p.load(in); return p; }
        } catch (IOException ignored) { }
        return p;
    }

    private static String cfg(String key, String envName, String def) {
        String v = CONFIG.getProperty(key);
        if (v == null || v.isBlank()) v = System.getenv(envName);
        return (v == null || v.isBlank()) ? def : v.trim();
    }

    private static boolean isEnabled() {
        return Boolean.parseBoolean(cfg("mail.enabled", "IDENTIX_MAIL_ENABLED", "false"));
    }

    // ── Public API (never throws, always asynchronous) ───────────────────────
    /** Confirmation sent to the citizen after a complaint is committed. */
    public static void sendSubmissionConfirmation(String toEmail, String citizenName,
            String trackingId, String complaintSubject, String category, String department) {
        try {
            String emailSubject = "IDENTIX: Complaint " + safe(trackingId) + " submitted";
            StringBuilder b = new StringBuilder();
            b.append("Dear ").append(greeting(citizenName)).append(",\n\n");
            b.append("Thank you for submitting your complaint to IDENTIX.\n\n");
            b.append("Tracking ID : ").append(safe(trackingId)).append('\n');
            if (notBlank(complaintSubject)) b.append("Subject     : ").append(complaintSubject.trim()).append('\n');
            if (notBlank(category))        b.append("Category    : ").append(category.trim()).append('\n');
            if (notBlank(department))      b.append("Department  : ").append(department.trim()).append('\n');
            b.append("Status      : Pending\n\n");
            b.append("You can track this complaint in the IDENTIX application using the tracking ID above.\n\n");
            b.append("Regards,\nIDENTIX Complaint Management\n");
            submit(toEmail, emailSubject, b.toString());
        } catch (Throwable t) {
            LOG.log(Level.WARNING, "Could not prepare submission email", t);
        }
    }

    /** Alert sent to a Super Admin or the relevant active Department Officer. */
    public static void sendAdminNewComplaint(String toEmail, String trackingId,
            String complaintSubject, String category, String department, String citizenName) {
        try {
            String emailSubject = "IDENTIX: New complaint " + safe(trackingId)
                    + (notBlank(department) ? " (" + department.trim() + ")" : "");
            StringBuilder b = new StringBuilder();
            b.append("A new complaint has been submitted to IDENTIX.\n\n");
            b.append("Tracking ID : ").append(safe(trackingId)).append('\n');
            if (notBlank(complaintSubject)) b.append("Subject     : ").append(complaintSubject.trim()).append('\n');
            if (notBlank(category))        b.append("Category    : ").append(category.trim()).append('\n');
            if (notBlank(department))      b.append("Department  : ").append(department.trim()).append('\n');
            if (notBlank(citizenName))     b.append("Citizen     : ").append(citizenName.trim()).append('\n');
            b.append("Status      : Pending\n\n");
            b.append("Please review the complaint in the IDENTIX admin portal.\n\n");
            b.append("Regards,\nIDENTIX Complaint Management\n");
            submit(toEmail, emailSubject, b.toString());
        } catch (Throwable t) {
            LOG.log(Level.WARNING, "Could not prepare admin alert", t);
        }
    }

    /**
     * One email per real status change. Resolved and Rejected use dedicated
     * wording; every other transition uses a generic template.
     */
    public static void sendStatusUpdate(String toEmail, String trackingId, String complaintSubject,
            String oldStatus, String newStatus, String remarks) {
        try {
            if (newStatus == null || newStatus.equals(oldStatus)) return;
            String emailSubject;
            String headline;
            if ("Resolved".equals(newStatus)) {
                emailSubject = "IDENTIX: Complaint " + safe(trackingId) + " resolved";
                headline = "Good news - your complaint has been resolved.";
            } else if ("Rejected".equals(newStatus)) {
                emailSubject = "IDENTIX: Complaint " + safe(trackingId) + " rejected";
                headline = "Your complaint has been reviewed and rejected.";
            } else {
                emailSubject = "IDENTIX: Complaint " + safe(trackingId) + " status updated";
                headline = "The status of your complaint has been updated.";
            }
            StringBuilder b = new StringBuilder();
            b.append("Dear Citizen,\n\n");
            b.append(headline).append("\n\n");
            b.append("Tracking ID     : ").append(safe(trackingId)).append('\n');
            if (notBlank(complaintSubject)) b.append("Subject         : ").append(complaintSubject.trim()).append('\n');
            b.append("Previous status : ").append(safe(oldStatus)).append('\n');
            b.append("New status      : ").append(safe(newStatus)).append('\n');
            if (notBlank(remarks)) b.append("Remarks         : ").append(remarks.trim()).append('\n');
            b.append('\n');
            b.append("You can view the full history in the IDENTIX application.\n\n");
            b.append("Regards,\nIDENTIX Complaint Management\n");
            submit(toEmail, emailSubject, b.toString());
        } catch (Throwable t) {
            LOG.log(Level.WARNING, "Could not prepare status email", t);
        }
    }

    /**
     * Welcome email sent to a citizen after successful self-registration.
     * Triggered from CitizenRegisterFrame.doRegister() after dao.addCitizen() commits.
     * Uses the existing asynchronous mechanism. No-op when mail.enabled=false.
     * Does not include passwords, CNIC, salts or hashes.
     */
    public static void sendRegistrationWelcome(String toEmail, String citizenName) {
        submit(toEmail, "IDENTIX: Welcome to your account", buildWelcomeBody(citizenName).toString());
    }

    private static StringBuilder buildWelcomeBody(String citizenName) {
        StringBuilder b = new StringBuilder();
        b.append("Dear ").append(greeting(citizenName)).append(",\n\n");
        b.append("Welcome to IDENTIX! Your citizen account was successfully created.\n\n");
        b.append("You can now log in to the IDENTIX application to submit complaints,\n");
        b.append("track the status of your complaints, and receive email updates.\n\n");
        b.append("Regards,\nIDENTIX Complaint Management\n");
        return b;
    }

    // ── Internals ────────────────────────────────────────────────────────────
    private static void submit(final String toEmail, final String emailSubject, final String body) {
        if (!isEnabled()) { LOG.fine("Mail disabled; skipping: " + emailSubject); return; }
        if (!notBlank(toEmail)) { LOG.fine("No recipient; skipping: " + emailSubject); return; }
        try {
            WORKER.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        sendNow(toEmail.trim(), emailSubject, body);
                    } catch (Throwable t) {
                        LOG.log(Level.WARNING, "Email send failed: " + emailSubject, t);
                    }
                }
            });
        } catch (RejectedExecutionException ex) {
            LOG.log(Level.WARNING, "Email queue rejected: " + emailSubject, ex);
        }
    }

    private static void sendNow(String toEmail, String emailSubject, String body)
            throws MessagingException, UnsupportedEncodingException {
        final String user = cfg("mail.smtp.username", "IDENTIX_MAIL_USERNAME", "");
        final String pass = cfg("mail.smtp.password", "IDENTIX_MAIL_PASSWORD", "");
        String from = cfg("mail.from", "IDENTIX_MAIL_FROM", user);
        String fromName = cfg("mail.from.name", "IDENTIX_MAIL_FROM_NAME", "IDENTIX");
        if (user.isEmpty() || pass.isEmpty() || from.isEmpty()) {
            LOG.warning("Mail credentials are not configured; skipping email.");
            return;
        }
        Properties props = new Properties();
        props.put("mail.smtp.host", cfg("mail.smtp.host", "IDENTIX_MAIL_SMTP_HOST", "smtp.gmail.com"));
        props.put("mail.smtp.port", cfg("mail.smtp.port", "IDENTIX_MAIL_SMTP_PORT", "587"));
        props.put("mail.smtp.auth", cfg("mail.smtp.auth", "IDENTIX_MAIL_SMTP_AUTH", "true"));
        props.put("mail.smtp.starttls.enable",
                cfg("mail.smtp.starttls.enable", "IDENTIX_MAIL_STARTTLS", "true"));
        props.put("mail.smtp.connectiontimeout",
                cfg("mail.smtp.connectiontimeout", "IDENTIX_MAIL_CONN_TIMEOUT", "10000"));
        props.put("mail.smtp.timeout", cfg("mail.smtp.timeout", "IDENTIX_MAIL_READ_TIMEOUT", "10000"));
        props.put("mail.smtp.writetimeout",
                cfg("mail.smtp.writetimeout", "IDENTIX_MAIL_WRITE_TIMEOUT", "10000"));

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(user, pass);
            }
        });
        MimeMessage msg = new MimeMessage(session);
        msg.setFrom(new InternetAddress(from, fromName, "UTF-8"));
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail, false));
        msg.setSubject(emailSubject, "UTF-8");
        msg.setText(body, "UTF-8");
        Transport.send(msg);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String safe(String s) {
        return (s == null || s.trim().isEmpty()) ? "-" : s.trim();
    }

    private static String greeting(String name) {
        return notBlank(name) ? name.trim() : "Citizen";
    }
}
