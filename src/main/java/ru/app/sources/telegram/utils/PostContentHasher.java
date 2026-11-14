package ru.app.sources.telegram.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * SHA-256 of a post's text, used only to detect whether an already-saved
 * post's content changed since the last parse — NOT a dedup key (that's
 * {@code (channel, postId)}, which is stable across edits).
 */
public final class PostContentHasher {

    private PostContentHasher() {
    }

    public static String sha256Hex(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed present on every JVM — this is unreachable.
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
