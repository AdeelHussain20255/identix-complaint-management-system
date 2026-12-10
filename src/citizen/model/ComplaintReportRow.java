package citizen.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class ComplaintReportRow implements Serializable {
    private static final long serialVersionUID = 1L;

    private String trackingId;
    private String citizenName;
    private String cnic;
    private String email;
    private String phone;
    private String address;
    private String cityName;
    private String provinceName;
    private String departmentName;
    private String categoryName;
    private String subject;
    private String description;
    private String status;
    private String assignedAdminName;
    private String adminRemarks;
    private LocalDateTime submittedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;

    public ComplaintReportRow() {}

    public String getTrackingId() { return trackingId; }
    public void setTrackingId(String v) { this.trackingId = v; }
    public String getCitizenName() { return citizenName; }
    public void setCitizenName(String v) { this.citizenName = v; }
    public String getCnic() { return cnic; }
    public void setCnic(String v) { this.cnic = v; }
    public String getEmail() { return email; }
    public void setEmail(String v) { this.email = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { this.phone = v; }
    public String getAddress() { return address; }
    public void setAddress(String v) { this.address = v; }
    public String getCityName() { return cityName; }
    public void setCityName(String v) { this.cityName = v; }
    public String getProvinceName() { return provinceName; }
    public void setProvinceName(String v) { this.provinceName = v; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String v) { this.departmentName = v; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String v) { this.categoryName = v; }
    public String getSubject() { return subject; }
    public void setSubject(String v) { this.subject = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getAssignedAdminName() { return assignedAdminName; }
    public void setAssignedAdminName(String v) { this.assignedAdminName = v; }
    public String getAdminRemarks() { return adminRemarks; }
    public void setAdminRemarks(String v) { this.adminRemarks = v; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime v) { this.submittedAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime v) { this.resolvedAt = v; }
}
