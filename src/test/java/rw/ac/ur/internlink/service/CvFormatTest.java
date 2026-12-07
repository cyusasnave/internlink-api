package rw.ac.ur.internlink.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CvFormatTest {

    private static byte[] b(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void acceptsCommonCvFormatsWhenContentMatches() {
        assertTrue(FileStorageService.cvContentMatches("pdf", b("%PDF-1.7 ...")));
        assertTrue(FileStorageService.cvContentMatches("docx", new byte[] {'P', 'K', 3, 4, 20, 0}));
        assertTrue(FileStorageService.cvContentMatches("odt", new byte[] {'P', 'K', 3, 4, 10, 0}));
        assertTrue(FileStorageService.cvContentMatches("doc", new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, 0}));
        assertTrue(FileStorageService.cvContentMatches("rtf", b("{\\rtf1\\ansi")));
        assertTrue(FileStorageService.cvContentMatches("png", new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10}));
        assertTrue(FileStorageService.cvContentMatches("jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}));
        assertTrue(FileStorageService.cvContentMatches("webp", b("RIFF....WEBPVP8 ")));
        assertTrue(FileStorageService.cvContentMatches("txt", b("Aline Mukamana\nComputer Science")));
    }

    @Test
    void rejectsMismatchedOrUnknownFiles() {
        assertFalse(FileStorageService.cvContentMatches("pdf", b("<html>not a pdf</html>")));
        assertFalse(FileStorageService.cvContentMatches("docx", b("%PDF-1.7")));
        assertFalse(FileStorageService.cvContentMatches("txt", new byte[] {'M', 'Z', 0, 0}));
        assertFalse(FileStorageService.cvContentMatches("exe", new byte[] {'M', 'Z'}));
        assertFalse(FileStorageService.cvContentMatches("html", b("<html>")));
        assertFalse(FileStorageService.cvContentMatches("", b("%PDF")));
    }
}
