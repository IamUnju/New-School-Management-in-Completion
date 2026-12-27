package com.schoolmanagement.shared.storage;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Upload content must match its type (OWASP: unrestricted file upload). */
class FileSignaturesTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};
    private static final byte[] ZIP = {'P', 'K', 3, 4, 20, 0};
    private static final byte[] OLE2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1, 0};
    private static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0};

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void acceptsEachTypeWithItsSignature() {
        assertThat(FileSignatures.matches("application/pdf", ascii("%PDF-1.7\n..."))).isTrue();
        assertThat(FileSignatures.matches("image/png", PNG)).isTrue();
        assertThat(FileSignatures.matches("image/jpeg", JPEG)).isTrue();
        assertThat(FileSignatures.matches("image/webp", ascii("RIFF\u0000\u0000\u0000\u0000WEBPVP8 "))).isTrue();
        assertThat(FileSignatures.matches("application/vnd.openxmlformats-officedocument.wordprocessingml.document", ZIP)).isTrue();
        assertThat(FileSignatures.matches("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ZIP)).isTrue();
        assertThat(FileSignatures.matches("application/msword", OLE2)).isTrue();
        assertThat(FileSignatures.matches("text/plain", ascii("Majina ya wanafunzi\n"))).isTrue();
        assertThat(FileSignatures.matches("text/csv", "first_name,last_name\nNeema,Mushi\n".getBytes(StandardCharsets.UTF_8))).isTrue();
    }

    @Test
    void refusesRenamedProgramsAndMismatches() {
        assertThat(FileSignatures.matches("application/pdf", EXE)).isFalse();
        assertThat(FileSignatures.matches("image/png", JPEG)).isFalse();
        assertThat(FileSignatures.matches("image/jpeg", ascii("<svg onload=alert(1)>"))).isFalse();
        assertThat(FileSignatures.matches("text/plain", EXE)).isFalse();
        assertThat(FileSignatures.matches("text/plain", new byte[]{'a', 0, 'b'})).isFalse();
        assertThat(FileSignatures.matches("text/plain", new byte[0])).isFalse();
        assertThat(FileSignatures.matches("image/webp", ascii("RIFF\u0000\u0000\u0000\u0000WAVEfmt "))).isFalse();
        assertThat(FileSignatures.matches("application/x-msdownload", EXE)).isFalse();
        assertThat(FileSignatures.matches(null, PNG)).isFalse();
    }

    @Test
    void verifiedStreamStillYieldsTheWholeFile() throws IOException {
        byte[] content = new byte[20_000];
        System.arraycopy(ascii("%PDF-1.4"), 0, content, 0, 8);
        InputStream checked = FileSignatures.verify("application/pdf", new ByteArrayInputStream(content));
        assertThat(checked.readAllBytes()).isEqualTo(content);
    }

    @Test
    void verifyReportsAFileContentError() {
        assertThatThrownBy(() -> FileSignatures.verify("application/pdf", new ByteArrayInputStream(EXE)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasFieldOrPropertyWithValue("code", "FILE_CONTENT");
    }
}
