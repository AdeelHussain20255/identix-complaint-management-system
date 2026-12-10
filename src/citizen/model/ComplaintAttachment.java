package citizen.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One media file attached to a complaint.
 *
 * Only metadata is stored in MySQL (complaint_attachments); the actual file
 * lives on disk under uploads/&lt;tracking id&gt;/ and is referenced by the
 * relative {@link #filePath}.
 */
public class ComplaintAttachment implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String TYPE_IMAGE = "IMAGE";
    public static final String TYPE_VIDEO = "VIDEO";

    private int           attachmentId;
    private int           complaintId;
    private String        fileName;     // original filename
    private String        filePath;     // relative path, e.g. uploads/CMP-2026-000021/attachment_01.jpg
    private String        fileType;     // IMAGE | VIDEO
    private long          fileSize;     // bytes
    private LocalDateTime uploadedAt;

    public ComplaintAttachment() {}

    public int           getAttachmentId()    { return attachmentId; }
    public void          setAttachmentId(int v){ this.attachmentId = v; }
    public int           getComplaintId()     { return complaintId; }
    public void          setComplaintId(int v){ this.complaintId = v; }
    public String        getFileName()        { return fileName; }
    public void          setFileName(String v){ this.fileName = v; }
    public String        getFilePath()        { return filePath; }
    public void          setFilePath(String v){ this.filePath = v; }
    public String        getFileType()        { return fileType; }
    public void          setFileType(String v){ this.fileType = v; }
    public long          getFileSize()        { return fileSize; }
    public void          setFileSize(long v)  { this.fileSize = v; }
    public LocalDateTime getUploadedAt()      { return uploadedAt; }
    public void          setUploadedAt(LocalDateTime v){ this.uploadedAt = v; }

    /** Human readable kind, used by the UI tables. */
    public String getDisplayType() {
        return TYPE_VIDEO.equals(fileType) ? "Video" : "Image";
    }
}
