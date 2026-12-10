package citizen.util;

import citizen.model.ComplaintAttachment;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Local attachment storage for complaints.
 *
 * Rules:
 *  - Images: JPG / JPEG / PNG, max 5 MB each.
 *  - Videos: MP4 only, max 25 MB each.
 *  - At most 5 files and 50 MB in total per complaint.
 *
 * Selected files are COPIED (never moved or deleted) into
 * uploads/&lt;tracking id&gt;/ by {@link #copyIntoComplaintFolder(List, String)}.
 * The database only receives relative paths and metadata.
 *
 * The extension and header checks are deliberately basic: they confirm the
 * file looks like the declared format, not that the media is fully valid.
 */
public final class AttachmentService {

    public static final int  MAX_FILES         = 5;
    public static final long MAX_IMAGE_BYTES   = 5L * 1024 * 1024;   // 5 MB
    public static final long MAX_VIDEO_BYTES   = 25L * 1024 * 1024;  // 25 MB
    public static final long MAX_TOTAL_BYTES   = 50L * 1024 * 1024;  // 50 MB
    public static final String UPLOAD_DIR_NAME = "uploads";

    private static final Set<String> IMAGE_EXTENSIONS =
        Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("jpg", "jpeg", "png")));
    private static final Set<String> VIDEO_EXTENSIONS =
        Collections.unmodifiableSet(new LinkedHashSet<>(Collections.singletonList("mp4")));

    private AttachmentService() {}

    // ── Selection validation (UI) ────────────────────────────────────────────
    /**
     * Validates files the citizen is about to add to an existing selection.
     *
     * @param alreadySelected files already in the pending list (may be empty)
     * @param candidates      newly chosen files
     * @return null when everything is valid, otherwise a clear error message
     */
    public static String validateSelection(List<File> alreadySelected, List<File> candidates) {
        List<File> existing = alreadySelected == null ? Collections.<File>emptyList() : alreadySelected;
        List<File> added    = candidates      == null ? Collections.<File>emptyList() : candidates;
        if (added.isEmpty()) return "No files were selected.";
        if (existing.size() + added.size() > MAX_FILES) {
            return "You can attach at most " + MAX_FILES + " files per complaint.";
        }

        Set<String> names = new HashSet<>();
        Set<String> paths = new HashSet<>();
        long total = 0;
        for (File f : existing) {
            if (f == null) continue;
            names.add(f.getName().toLowerCase(Locale.ROOT));
            paths.add(canonicalPath(f));
            if (f.isFile()) total += f.length();
        }

        for (File f : added) {
            if (f == null) return "One of the selected files could not be read.";
            String name = f.getName();
            if (name.length() > 255) {
                return "Filename is too long (max 255 characters): " + name;
            }
            if (!f.isFile()) {
                return "File not found: " + name;
            }
            if (!f.canRead()) {
                return "File is not readable: " + name;
            }
            String ext = extensionOfName(name);
            if (!isAllowedExtension(ext)) {
                return "Unsupported file type: " + name
                     + "\n\nAllowed formats: JPG, JPEG, PNG and MP4.";
            }
            long size = f.length();
            if (size <= 0) return "File is empty: " + name;
            long max = isImageExtension(ext) ? MAX_IMAGE_BYTES : MAX_VIDEO_BYTES;
            if (size > max) {
                return "File is too large: " + name + "\n\n"
                     + (isImageExtension(ext) ? "Images may be at most 5 MB." : "Videos may be at most 25 MB.")
                     + "\nThis file is " + formatSize(size) + ".";
            }
            String detected = detectSignature(f);
            String expected = signatureKindFor(ext);
            if (detected == null || !detected.equals(expected)) {
                return "The file content does not match its extension: " + name;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (names.contains(lower)) {
                return "Duplicate filename selected: " + name
                     + "\n\nRename one of the files or remove it from the selection.";
            }
            String path = canonicalPath(f);
            if (paths.contains(path)) {
                return "The same file was selected more than once: " + name;
            }
            names.add(lower);
            paths.add(path);
            total += size;
        }
        if (total > MAX_TOTAL_BYTES) {
            return "Attachments exceed the 50 MB combined limit.\n\n"
                 + "Current selection: " + formatSize(total) + ".";
        }
        return null;
    }

    // ── Copy into uploads/<tracking id>/ ─────────────────────────────────────
    /**
     * Copies the selected files into a NEW uploads/&lt;trackingId&gt;/ folder and
     * returns the metadata rows to insert. Source files are never moved or
     * deleted.
     *
     * Call this only after the final tracking id exists and before the
     * attachment rows are inserted. The folder must not already exist: it is
     * created by this call, so the caller may later remove exactly the files
     * listed in the returned rows without touching another submission's data.
     *
     * @throws IOException on any validation, permission or copy failure; files
     *         copied during the failed call are removed again
     */
    public static List<ComplaintAttachment> copyIntoComplaintFolder(List<File> files, String trackingId)
            throws IOException {
        List<File> list = files == null ? Collections.<File>emptyList() : files;
        if (list.isEmpty()) return new ArrayList<>();
        if (trackingId == null || !trackingId.matches("CMP-\\d{4}-\\d{6,}")) {
            throw new IOException("Invalid complaint tracking id for attachment storage.");
        }

        // Re-validate: a file may have changed, vanished or become unreadable
        // between selection and submission.
        String invalid = validateSelection(Collections.<File>emptyList(), list);
        if (invalid != null) throw new IOException(invalid);

        Path root = uploadsRoot();
        Path folder = root.resolve(trackingId).normalize();
        if (!folder.startsWith(root) || folder.equals(root)) {
            throw new IOException("Invalid attachment folder path.");
        }
        // A pre-existing folder may belong to another submission; never reuse,
        // overwrite or delete it.
        if (Files.exists(folder)) {
            throw new IOException("The attachment folder already exists for " + trackingId
                    + ". Refusing to reuse or overwrite it.");
        }
        try {
            Files.createDirectory(folder);
        } catch (FileAlreadyExistsException ex) {
            throw new IOException("The attachment folder already exists for " + trackingId
                    + ". Refusing to reuse or overwrite it.", ex);
        }
        if (!Files.isWritable(folder)) {
            removeFolderIfEmptyQuietly(folder);
            throw new IOException("The uploads folder is not writable: " + folder);
        }

        List<ComplaintAttachment> result = new ArrayList<>();
        List<Path> created = new ArrayList<>();
        try {
            int index = 1;
            for (File source : list) {
                String ext = extensionOfName(source.getName());
                String storedName = uniqueStoredName(folder, index, ext);
                Path target = folder.resolve(storedName);
                // Record before copying so a partially written file is removed too.
                created.add(target);
                Files.copy(source.toPath(), target);

                ComplaintAttachment a = new ComplaintAttachment();
                a.setFileName(source.getName());
                a.setFilePath(UPLOAD_DIR_NAME + "/" + trackingId + "/" + storedName);
                a.setFileType(isImageExtension(ext)
                        ? ComplaintAttachment.TYPE_IMAGE
                        : ComplaintAttachment.TYPE_VIDEO);
                a.setFileSize(Files.size(target));
                result.add(a);
                index++;
            }
            return result;
        } catch (IOException | RuntimeException ex) {
            // Remove only the files this call created, then the folder if empty.
            deleteFilesQuietly(created);
            removeFolderIfEmptyQuietly(folder);
            if (ex instanceof IOException) throw (IOException) ex;
            throw new IOException("Could not copy attachment files: " + ex.getMessage(), ex);
        }
    }

    /**
     * Best-effort removal of attachment files created by a failed submission.
     * Only the stored paths listed in {@code saved} are deleted; the complaint
     * folder is removed only when it is empty. Unrelated files and pre-existing
     * folders are never touched.
     */
    public static void deleteCopiedAttachments(String trackingId, List<ComplaintAttachment> saved) {
        if (trackingId == null || !trackingId.matches("CMP-\\d{4}-\\d{6,}")) return;
        if (saved == null || saved.isEmpty()) return;

        Path root = uploadsRootPath();
        Path folder = root.resolve(trackingId).normalize();
        if (!folder.startsWith(root) || folder.equals(root)) return;

        String prefix = UPLOAD_DIR_NAME + "/" + trackingId + "/";
        List<Path> targets = new ArrayList<>();
        for (ComplaintAttachment a : saved) {
            if (a == null) continue;
            String stored = a.getFilePath();
            if (stored == null || !stored.startsWith(prefix)) continue;
            try {
                Path p = resolveStoredPath(stored);
                if (folder.equals(p.getParent())) targets.add(p);
            } catch (IOException ignore) {
                // Invalid stored path: nothing safe to delete for this row.
            }
        }
        deleteFilesQuietly(targets);
        removeFolderIfEmptyQuietly(folder);
    }

    private static void deleteFilesQuietly(List<Path> files) {
        for (Path p : files) {
            try {
                if (Files.isRegularFile(p)) Files.deleteIfExists(p);
            } catch (IOException ex) {
                System.err.println("Could not remove attachment file " + p + ": " + ex.getMessage());
            }
        }
    }

    private static void removeFolderIfEmptyQuietly(Path folder) {
        try {
            if (!Files.isDirectory(folder)) return;
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
                if (stream.iterator().hasNext()) return;   // never delete unrelated content
            }
            Files.deleteIfExists(folder);
        } catch (IOException ex) {
            System.err.println("Could not remove empty attachment folder " + folder + ": " + ex.getMessage());
        }
    }

    // ── Safe reads (admin) ───────────────────────────────────────────────────
    /**
     * Resolves a stored relative path and guarantees it stays inside uploads/.
     * Database values are never trusted as arbitrary filesystem paths.
     */
    public static Path resolveStoredPath(String storedRelativePath) throws IOException {
        if (storedRelativePath == null || storedRelativePath.trim().isEmpty()) {
            throw new IOException("Attachment path is empty.");
        }
        Path relative;
        try {
            relative = Paths.get(storedRelativePath);
        } catch (InvalidPathException ex) {
            throw new IOException("Attachment path is invalid.");
        }
        if (relative.isAbsolute()) {
            throw new IOException("Attachment path must be relative.");
        }
        Path root = uploadsRootPath();
        Path absolute = Paths.get("").toAbsolutePath().normalize().resolve(relative).normalize();
        if (!absolute.startsWith(root) || absolute.equals(root)) {
            throw new IOException("Attachment path is outside the uploads folder.");
        }
        return absolute;
    }

    public static Path uploadsRoot() throws IOException {
        Path root = uploadsRootPath();
        Files.createDirectories(root);
        if (!Files.isDirectory(root)) {
            throw new IOException("The uploads path is not a directory: " + root);
        }
        if (!Files.isWritable(root)) {
            throw new IOException("The uploads folder is not writable: " + root);
        }
        return root;
    }

    public static Path uploadsRootPath() {
        return Paths.get(UPLOAD_DIR_NAME).toAbsolutePath().normalize();
    }

    // ── Small helpers ────────────────────────────────────────────────────────
    public static boolean isAllowedExtension(String ext) {
        return isImageExtension(ext) || isVideoExtension(ext);
    }

    public static boolean isImageExtension(String ext) {
        return ext != null && IMAGE_EXTENSIONS.contains(ext.toLowerCase(Locale.ROOT));
    }

    public static boolean isVideoExtension(String ext) {
        return ext != null && VIDEO_EXTENSIONS.contains(ext.toLowerCase(Locale.ROOT));
    }

    /** Lower-case extension without the dot, or "" when the name has none. */
    public static String extensionOfName(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** "Image" / "Video" for a pending source file, used by the citizen table. */
    public static String displayType(File f) {
        return isImageExtension(extensionOfName(f.getName())) ? "Image" : "Video";
    }

    public static long totalBytes(List<File> files) {
        long total = 0;
        if (files != null) for (File f : files) if (f != null && f.isFile()) total += f.length();
        return total;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb);
        return String.format(Locale.ROOT, "%.1f MB", kb / 1024.0);
    }

    private static String canonicalPath(File f) {
        try {
            return f.getCanonicalPath();
        } catch (IOException ex) {
            return f.getAbsolutePath();
        }
    }

    private static String uniqueStoredName(Path folder, int index, String ext) {
        String base = String.format(Locale.ROOT, "attachment_%02d", index);
        String name = base + "." + ext;
        int suffix = 2;
        while (Files.exists(folder.resolve(name))) {
            name = base + "_" + suffix + "." + ext;
            suffix++;
        }
        return name;
    }

    /**
     * Basic signature sniffing: JPEG, PNG or MP4 "ftyp" box at offset 4.
     * This does not validate that the whole media file is playable.
     */
    private static String detectSignature(File f) {
        byte[] header = new byte[8];
        int read = 0;
        try (InputStream in = new FileInputStream(f)) {
            while (read < header.length) {
                int r = in.read(header, read, header.length - read);
                if (r < 0) break;
                read += r;
            }
        } catch (IOException ex) {
            return null;
        }
        if (read >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "jpeg";
        }
        if (read >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                && (header[4] & 0xFF) == 0x0D && (header[5] & 0xFF) == 0x0A
                && (header[6] & 0xFF) == 0x1A && (header[7] & 0xFF) == 0x0A) {
            return "png";
        }
        if (read >= 8
                && header[4] == 'f' && header[5] == 't' && header[6] == 'y' && header[7] == 'p') {
            return "mp4";
        }
        return null;
    }

    private static String signatureKindFor(String ext) {
        if ("png".equals(ext)) return "png";
        if ("mp4".equals(ext)) return "mp4";
        return "jpeg";   // jpg / jpeg
    }
}
