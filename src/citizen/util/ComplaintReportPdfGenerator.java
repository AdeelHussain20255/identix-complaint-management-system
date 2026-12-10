package citizen.util;

import citizen.model.ComplaintReportRow;
import citizen.model.Department;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ComplaintReportPdfGenerator {

    private static final String REGULAR_FONT = "/citizen/resources/fonts/DejaVuSans.ttf";
    private static final String BOLD_FONT = "/citizen/resources/fonts/DejaVuSans-Bold.ttf";
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float MARGIN = 48f;
    private static final float BOTTOM_MARGIN = 42f;
    private static final float BODY_SIZE = 10f;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - (2 * MARGIN);
    private static final float COMPLAINT_HEADER_KEEP_WITH_NEXT = 84f;
    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final float[] HEADER_COLOR = {0.05f, 0.18f, 0.34f};
    private static final float[] TEXT_COLOR = {0.12f, 0.12f, 0.12f};
    private static final float[] MUTED_COLOR = {0.38f, 0.38f, 0.38f};
    private static final String ASCII_PUNCTUATION =
        "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";
    private static final String LATIN_PUNCTUATION =
        "\u00A1\u00BF\u00AB\u00BB\u00B7\u2018\u2019\u201C\u201D\u2013\u2014\u2026";

    public static void generate(File target,
                                Department department,
                                List<ComplaintReportRow> rows,
                                LocalDateTime generatedAt,
                                boolean overwriteConfirmed) throws IOException {
        if (target == null) {
            throw new IOException("No destination file selected.");
        }
        if (department == null) {
            throw new IOException("No department selected.");
        }

        List<ComplaintReportRow> reportRows = rows == null
            ? Collections.<ComplaintReportRow>emptyList()
            : rows;
        LocalDateTime timestamp = generatedAt == null ? LocalDateTime.now() : generatedAt;

        Path targetPath = target.toPath().toAbsolutePath();
        Path parent = targetPath.getParent();
        if (parent == null || !Files.isDirectory(parent)) {
            throw new IOException("Destination folder does not exist: " + parent);
        }
        if (!overwriteConfirmed && Files.exists(targetPath)) {
            throw new IOException("Destination file already exists: " + targetPath);
        }

        Path temp = Files.createTempFile(parent, "identix-report-", ".pdf.tmp");
        boolean moved = false;
        Throwable failure = null;

        try {
            try (PDDocument document = new PDDocument()) {
                PDType0Font regular = loadFont(document, REGULAR_FONT);
                PDType0Font bold = loadFont(document, BOLD_FONT);
                String departmentName = safe(department.getName());

                validateReport(departmentName, reportRows, regular, bold);

                DocumentWriter writer = new DocumentWriter(
                    document, regular, bold, departmentName, timestamp.format(DATE_FORMAT));
                try {
                    writer.writeReport(reportRows);
                } finally {
                    writer.close();
                }
                writer.writePageNumbers(regular);
                document.save(temp.toFile());
            }

            if (overwriteConfirmed) {
                Files.move(temp, targetPath, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temp, targetPath);
            }
            moved = true;
        } catch (IOException | RuntimeException e) {
            failure = e;
            throw e;
        } finally {
            if (!moved) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException cleanup) {
                    if (failure != null) {
                        failure.addSuppressed(cleanup);
                    } else {
                        throw cleanup;
                    }
                }
            }
        }
    }

    private static PDType0Font loadFont(PDDocument document, String resource) throws IOException {
        try (InputStream in = ComplaintReportPdfGenerator.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Bundled font not found: " + resource);
            }
            return PDType0Font.load(document, in);
        }
    }

    private static void validateReport(String departmentName,
                                       List<ComplaintReportRow> rows,
                                       PDFont regular,
                                       PDFont bold) throws IOException {
        validateText(departmentName, bold, "department name", null);
        for (ComplaintReportRow row : rows) {
            String trackingId = safe(row.getTrackingId());
            validateText(row.getTrackingId(), regular, "tracking ID", trackingId);
            validateText(row.getCitizenName(), regular, "citizen name", trackingId);
            validateText(row.getCnic(), regular, "CNIC", trackingId);
            validateText(row.getEmail(), regular, "email", trackingId);
            validateText(row.getPhone(), regular, "phone", trackingId);
            validateText(row.getAddress(), regular, "address", trackingId);
            validateText(row.getCityName(), regular, "city", trackingId);
            validateText(row.getProvinceName(), regular, "province", trackingId);
            validateText(row.getCategoryName(), regular, "category", trackingId);
            validateText(row.getSubject(), regular, "subject", trackingId);
            validateText(row.getDescription(), regular, "description", trackingId);
            validateText(row.getStatus(), regular, "status", trackingId);
            validateText(row.getAssignedAdminName(), regular, "assigned officer", trackingId);
            validateText(row.getAdminRemarks(), regular, "admin remarks", trackingId);
        }
    }

    private static void validateText(String text, PDFont font, String field, String trackingId) throws IOException {
        if (text == null) {
            return;
        }
        String normalized = normalize(text);
        for (int i = 0; i < normalized.length(); ) {
            int codePoint = normalized.codePointAt(i);
            if (codePoint == '\n') {
                i += Character.charCount(codePoint);
                continue;
            }
            validateLanguageScope(codePoint, field, trackingId);
            validateFontCoverage(codePoint, font, field, trackingId);
            i += Character.charCount(codePoint);
        }
    }

    private static void validateLanguageScope(int codePoint, String field, String trackingId) throws IOException {
        if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
            return;
        }
        if (codePoint >= '0' && codePoint <= '9') {
            return;
        }
        if (isAllowedPunctuation(codePoint)) {
            return;
        }
        if (Character.isLetter(codePoint)
                && Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN) {
            return;
        }
        int type = Character.getType(codePoint);
        if (type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK) {
            return;
        }
        throw unsupportedCharacter(codePoint, field, trackingId);
    }

    private static void validateFontCoverage(int codePoint,
                                             PDFont font,
                                             String field,
                                             String trackingId) throws IOException {
        String single = new String(Character.toChars(codePoint));
        try {
            font.encode(single);
        } catch (IOException | IllegalArgumentException e) {
            throw unsupportedGlyph(codePoint, field, trackingId, e);
        }
    }

    private static boolean isAllowedPunctuation(int codePoint) {
        return ASCII_PUNCTUATION.indexOf(codePoint) >= 0
            || LATIN_PUNCTUATION.indexOf(codePoint) >= 0;
    }

    private static IOException unsupportedCharacter(int codePoint, String field, String trackingId) {
        return new IOException(
            "Unsupported character " + formatCodePoint(codePoint) + " in " + location(field, trackingId)
                + ". Only Latin letters, numbers, whitespace and standard punctuation are allowed.");
    }

    private static IOException unsupportedGlyph(int codePoint, String field, String trackingId, Exception cause) {
        return new IOException(
            "Unsupported glyph " + formatCodePoint(codePoint) + " in " + location(field, trackingId),
            cause);
    }

    private static String formatCodePoint(int codePoint) {
        return String.format(Locale.ROOT, "U+%04X", codePoint);
    }

    private static String location(String field, String trackingId) {
        return trackingId == null || trackingId.isBlank()
            ? field
            : field + " for " + trackingId;
    }

    private static String normalize(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
    }

    private static String safe(String text) {
        return text == null || text.isBlank() ? "Not recorded" : text;
    }

    private static final class DocumentWriter {

        private final PDDocument document;
        private final PDFont regular;
        private final PDFont bold;
        private final String departmentName;
        private final String generatedText;
        private PDPageContentStream stream;
        private float y;

        private DocumentWriter(PDDocument document,
                               PDFont regular,
                               PDFont bold,
                               String departmentName,
                               String generatedText) throws IOException {
            this.document = document;
            this.regular = regular;
            this.bold = bold;
            this.departmentName = departmentName;
            this.generatedText = generatedText;
            startPage(true);
        }

        private void startPage(boolean first) throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
            if (first) {
                writeFirstHeader();
            } else {
                writeContinuationHeader();
            }
        }

        private void writeFirstHeader() throws IOException {
            drawText("IDENTIX", bold, 24f, MARGIN, y, HEADER_COLOR);
            y -= 30f;
            drawText("Department Complaint Report", bold, 14f, MARGIN, y, HEADER_COLOR);
            y -= 22f;
            drawText("Department: " + departmentName, regular, 11f, MARGIN, y, TEXT_COLOR);
            y -= 16f;
            drawText("Generated: " + generatedText, regular, 9f, MARGIN, y, MUTED_COLOR);
            y -= 20f;
            drawRule();
            y -= 10f;
        }

        private void writeContinuationHeader() throws IOException {
            drawText("IDENTIX - Department Complaint Report", bold, 9f, MARGIN, y, HEADER_COLOR);
            y -= 13f;
            drawText(departmentName, regular, 8.5f, MARGIN, y, MUTED_COLOR);
            y -= 13f;
            drawRule();
            y -= 10f;
        }

        private void writeReport(List<ComplaintReportRow> rows) throws IOException {
            if (rows.isEmpty()) {
                writeSectionHeader("Report Contents");
                writeParagraph("No complaints found for this department.", regular, BODY_SIZE, MARGIN, CONTENT_WIDTH);
                return;
            }

            for (int i = 0; i < rows.size(); i++) {
                ComplaintReportRow row = rows.get(i);
                writeComplaintHeader(i + 1, rows.size(), row);
                writeSectionHeader("Citizen Information");
                writeField("Name", row.getCitizenName());
                writeField("CNIC", row.getCnic());
                writeField("Email", row.getEmail());
                writeField("Phone", row.getPhone());
                writeField("Address", row.getAddress());
                writeField("City / Province", joinCityProvince(row));
                writeSectionHeader("Complaint Details");
                writeField("Category", row.getCategoryName());
                writeField("Subject", row.getSubject());
                writeField("Status", row.getStatus());
                writeField("Assigned Officer", row.getAssignedAdminName());
                writeField("Submitted", formatDate(row.getSubmittedAt()));
                writeField("Last Updated", formatDate(row.getUpdatedAt()));
                writeField("Resolved", formatDate(row.getResolvedAt()));
                writeField("Description", row.getDescription());
                writeField("Admin Remarks", row.getAdminRemarks());
                y -= 6f;
            }
        }

        private void writeComplaintHeader(int index, int total, ComplaintReportRow row) throws IOException {
            ensureSpace(COMPLAINT_HEADER_KEEP_WITH_NEXT);
            drawText("Complaint " + index + " of " + total, bold, 12f, MARGIN, y, HEADER_COLOR);
            y -= 17f;
            drawText("Tracking ID: " + safe(row.getTrackingId()) + "    Status: " + safe(row.getStatus()),
                regular, 10f, MARGIN, y, TEXT_COLOR);
            y -= 15f;
            drawRule();
            y -= 8f;
        }

        private void writeSectionHeader(String text) throws IOException {
            ensureSpace(30f);
            drawText(text, bold, 11.5f, MARGIN, y, HEADER_COLOR);
            y -= 17f;
        }

        private void writeField(String label, String value) throws IOException {
            writeParagraph(label + ": " + safe(value), regular, BODY_SIZE, MARGIN, CONTENT_WIDTH);
        }

        private void writeParagraph(String text,
                                    PDFont font,
                                    float size,
                                    float x,
                                    float maxWidth) throws IOException {
            String normalized = normalize(text);
            String[] paragraphs = normalized.split("\n", -1);
            for (String paragraph : paragraphs) {
                List<String> lines = wrap(paragraph, font, size, maxWidth);
                if (lines.isEmpty()) {
                    lines.add("");
                }
                for (String line : lines) {
                    float leading = size * 1.4f;
                    ensureSpace(leading);
                    if (!line.isEmpty()) {
                        drawText(line, font, size, x, y, TEXT_COLOR);
                    }
                    y -= leading;
                }
            }
        }

        private List<String> wrap(String text,
                                  PDFont font,
                                  float size,
                                  float maxWidth) throws IOException {
            List<String> lines = new ArrayList<>();
            String trimmed = text == null ? "" : text.trim();
            if (trimmed.isEmpty()) {
                lines.add("");
                return lines;
            }

            String[] words = trimmed.split("\\s+");
            StringBuilder line = new StringBuilder();
            for (String word : words) {
                List<String> chunks = splitWord(word, font, size, maxWidth);
                for (String chunk : chunks) {
                    String candidate = line.length() == 0 ? chunk : line + " " + chunk;
                    if (line.length() > 0 && width(candidate, font, size) > maxWidth) {
                        lines.add(line.toString());
                        line.setLength(0);
                        line.append(chunk);
                    } else {
                        if (line.length() > 0) {
                            line.append(' ');
                        }
                        line.append(chunk);
                    }
                }
            }
            if (line.length() > 0) {
                lines.add(line.toString());
            }
            return lines;
        }

        private List<String> splitWord(String word,
                                       PDFont font,
                                       float size,
                                       float maxWidth) throws IOException {
            List<String> chunks = new ArrayList<>();
            if (width(word, font, size) <= maxWidth) {
                chunks.add(word);
                return chunks;
            }

            StringBuilder chunk = new StringBuilder();
            for (int i = 0; i < word.length(); ) {
                int codePoint = word.codePointAt(i);
                String character = new String(Character.toChars(codePoint));
                String candidate = chunk.toString() + character;
                if (chunk.length() > 0 && width(candidate, font, size) > maxWidth) {
                    chunks.add(chunk.toString());
                    chunk.setLength(0);
                }
                chunk.append(character);
                i += Character.charCount(codePoint);
            }
            if (chunk.length() > 0) {
                chunks.add(chunk.toString());
            }
            return chunks;
        }

        private float width(String text, PDFont font, float size) throws IOException {
            return font.getStringWidth(text) / 1000f * size;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < BOTTOM_MARGIN) {
                startPage(false);
            }
        }

        private void drawRule() throws IOException {
            stream.setStrokingColor(0.78f, 0.78f, 0.78f);
            stream.setLineWidth(0.6f);
            stream.moveTo(MARGIN, y);
            stream.lineTo(PAGE_WIDTH - MARGIN, y);
            stream.stroke();
            stream.setStrokingColor(0f, 0f, 0f);
        }

        private void drawText(String text,
                              PDFont font,
                              float size,
                              float x,
                              float lineY,
                              float[] color) throws IOException {
            stream.setNonStrokingColor(color[0], color[1], color[2]);
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(x, lineY);
            stream.showText(text);
            stream.endText();
        }

        private void writePageNumbers(PDFont font) throws IOException {
            int total = document.getNumberOfPages();
            for (int i = 0; i < total; i++) {
                PDPage page = document.getPage(i);
                String text = "Page " + (i + 1) + " of " + total;
                float textWidth = width(text, font, 8.5f);
                try (PDPageContentStream footer = new PDPageContentStream(
                        document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    footer.setNonStrokingColor(MUTED_COLOR[0], MUTED_COLOR[1], MUTED_COLOR[2]);
                    footer.beginText();
                    footer.setFont(font, 8.5f);
                    footer.newLineAtOffset((PAGE_WIDTH - textWidth) / 2f, 26f);
                    footer.showText(text);
                    footer.endText();
                }
            }
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        private static String joinCityProvince(ComplaintReportRow row) {
            String city = row.getCityName();
            String province = row.getProvinceName();
            if ((city == null || city.isBlank()) && (province == null || province.isBlank())) {
                return "Not recorded";
            }
            if (city == null || city.isBlank()) {
                return province;
            }
            if (province == null || province.isBlank()) {
                return city;
            }
            return city + ", " + province;
        }

        private static String formatDate(LocalDateTime value) {
            return value == null ? "Not recorded" : value.format(DATE_FORMAT);
        }
    }
}
