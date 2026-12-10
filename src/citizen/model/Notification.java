package citizen.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** One row of the notifications table (a permanent in-app inbox entry). */
public class Notification implements Serializable {
    private static final long serialVersionUID = 1L;

    // Match the SQL ENUM values exactly.
    public static final String REGISTRATION        = "REGISTRATION";
    public static final String COMPLAINT_SUBMITTED = "COMPLAINT_SUBMITTED";
    public static final String STATUS_CHANGED      = "STATUS_CHANGED";
    public static final String RESOLVED            = "RESOLVED";
    public static final String REJECTED            = "REJECTED";

    private int           notificationId;
    private int           citizenId;
    private Integer       complaintId;   // null for REGISTRATION
    private String        type;
    private String        title;
    private String        message;
    private boolean       read;
    private LocalDateTime createdAt;

    public Notification() {}

    public int           getNotificationId()          { return notificationId; }
    public void          setNotificationId(int v)     { this.notificationId = v; }
    public int           getCitizenId()               { return citizenId; }
    public void          setCitizenId(int v)          { this.citizenId = v; }
    public Integer       getComplaintId()             { return complaintId; }
    public void          setComplaintId(Integer v)    { this.complaintId = v; }
    public String        getType()                    { return type; }
    public void          setType(String v)            { this.type = v; }
    public String        getTitle()                   { return title; }
    public void          setTitle(String v)           { this.title = v; }
    public String        getMessage()                 { return message; }
    public void          setMessage(String v)         { this.message = v; }
    public boolean       isRead()                     { return read; }
    public void          setRead(boolean v)           { this.read = v; }
    public LocalDateTime getCreatedAt()               { return createdAt; }
    public void          setCreatedAt(LocalDateTime v){ this.createdAt = v; }
}
