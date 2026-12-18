package com.rahul.insurance.service;

import java.util.Optional;

/**
 * Works out a file's real type from its first bytes ("magic numbers").
 * The browser's Content-Type and the file extension can both be faked,
 * so we never trust them for security decisions.
 */
public final class FileTypeDetector {

    private FileTypeDetector() {}

    public record FileType(String contentType, String extension) {}

    public static final FileType PDF = new FileType("application/pdf", "pdf");
    public static final FileType PNG = new FileType("image/png", "png");
    public static final FileType JPEG = new FileType("image/jpeg", "jpg");

    public static Optional<FileType> detect(byte[] b) {
        if (b == null || b.length < 8) return Optional.empty();
        if (b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') return Optional.of(PDF);
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
            && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) return Optional.of(PNG);
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return Optional.of(JPEG);
        return Optional.empty();
    }
}
