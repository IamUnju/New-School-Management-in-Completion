package com.schoolmanagement.shared.storage;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;

/**
 * Checks that an upload's content matches the type its name (or declared content type) claims, using the leading
 * "magic" bytes. A file extension is only a claim: without this, a program renamed {@code report.pdf} would be stored
 * and later served to other users with a PDF content type (OWASP: unrestricted file upload).
 *
 * <p>Supported: PDF, PNG, JPEG, WebP, Office Open XML (docx / xlsx / pptx, which are ZIP files), legacy Office
 * (doc / xls / ppt, OLE2), and plain text / CSV (no NUL bytes and no executable header). Any other type is refused.
 */
public final class FileSignatures {

    /** How many leading bytes are inspected (enough for every signature and a text sample). */
    static final int SAMPLE = 512;

    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP = {'W', 'E', 'B', 'P'};
    private static final byte[] ZIP = {'P', 'K', 0x03, 0x04};
    private static final byte[] OLE2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
    private static final byte[] WINDOWS_EXE = {'M', 'Z'};
    private static final byte[] ELF = {0x7F, 'E', 'L', 'F'};

    private FileSignatures() {
    }

    /**
     * Verifies the content against the content type and returns a stream that still yields every byte (the sample is
     * read through a mark / reset buffer, so the caller stores the whole file).
     *
     * @throws BusinessRuleViolationException {@code FILE_CONTENT} when the bytes do not match the type
     */
    public static InputStream verify(String contentType, InputStream content) {
        BufferedInputStream buffered = content instanceof BufferedInputStream b ? b : new BufferedInputStream(content, 8192);
        byte[] head;
        try {
            buffered.mark(SAMPLE + 1);
            head = buffered.readNBytes(SAMPLE);
            buffered.reset();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (!matches(contentType, head)) {
            throw new BusinessRuleViolationException("FILE_CONTENT",
                    "The file's content does not match its type. Upload the original document.");
        }
        return buffered;
    }

    /** True when the leading bytes fit the content type (package-visible for tests). */
    static boolean matches(String contentType, byte[] head) {
        if (contentType == null) {
            return false;
        }
        return switch (contentType) {
            case "application/pdf" -> startsWith(head, PDF);
            case "image/png" -> startsWith(head, PNG);
            case "image/jpeg" -> startsWith(head, JPEG);
            case "image/webp" -> startsWith(head, RIFF) && head.length >= 12 && Arrays.equals(head, 8, 12, WEBP, 0, 4);
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                 "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                 "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> startsWith(head, ZIP);
            case "application/msword", "application/vnd.ms-excel", "application/vnd.ms-powerpoint" -> startsWith(head, OLE2);
            case "text/plain", "text/csv" -> isText(head);
            default -> false;
        };
    }

    private static boolean isText(byte[] head) {
        if (head.length == 0 || startsWith(head, WINDOWS_EXE) || startsWith(head, ELF)) {
            return false;
        }
        for (byte b : head) {
            if (b == 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(data, 0, prefix.length, prefix, 0, prefix.length);
    }
}
