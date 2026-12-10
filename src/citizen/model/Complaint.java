package citizen.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Complaint implements Serializable {
    private static final long serialVersionUID = 1L;

    private int           id;
    private String        trackingId;
    private int           citizenId;
    private String        citizenName;   // joined field (not stored)
    private int           categoryId;
    private String        category;      // category name (joined)
    private String        departmentName;// joined via categories
    private Integer       assignedAdminId;
    private String        assignedAdminName; // joined
    private String        subject;
    private String        description;
    private String        status;        // Pending | In Progress | Resolved | Rejected
    private String        adminRemarks;
    private LocalDateTime submittedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;

    public Complaint() {}

    // ── Getters / Setters ────────────────────────────────────────────────────
    public int           getId()             { return id; }
    public void          setId(int v)        { this.id = v; }
    public String        getTrackingId()     { return trackingId; }
    public void          setTrackingId(String v){ this.trackingId = v; }
    public int           getCitizenId()      { return citizenId; }
    public void          setCitizenId(int v) { this.citizenId = v; }
    public String        getCitizenName()    { return citizenName; }
    public void          setCitizenName(String v){ this.citizenName = v; }
    public int           getCategoryId()     { return categoryId; }
    public void          setCategoryId(int v){ this.categoryId = v; }
    public String        getDepartmentName() { return departmentName; }
    public void          setDepartmentName(String v){ this.departmentName = v; }
    public Integer       getAssignedAdminId(){ return assignedAdminId; }
    public void          setAssignedAdminId(Integer v){ this.assignedAdminId = v; }
    public String        getAssignedAdminName(){ return assignedAdminName; }
    public void          setAssignedAdminName(String v){ this.assignedAdminName = v; }
    public LocalDateTime getResolvedAt()     { return resolvedAt; }
    public void          setResolvedAt(LocalDateTime v){ this.resolvedAt = v; }
    public String        getCategory()       { return category; }
    public void          setCategory(String v){ this.category = v; }
    public String        getSubject()        { return subject; }
    public void          setSubject(String v){ this.subject = v; }
    public String        getDescription()    { return description; }
    public void          setDescription(String v){ this.description = v; }
    public String        getStatus()         { return status; }
    public void          setStatus(String v) { this.status = v; }
    public String        getAdminRemarks()   { return adminRemarks; }
    public void          setAdminRemarks(String v){ this.adminRemarks = v; }
    public LocalDateTime getSubmittedAt()    { return submittedAt; }
    public void          setSubmittedAt(LocalDateTime v){ this.submittedAt = v; }
    public LocalDateTime getUpdatedAt()      { return updatedAt; }
    public void          setUpdatedAt(LocalDateTime v){ this.updatedAt = v; }
}
