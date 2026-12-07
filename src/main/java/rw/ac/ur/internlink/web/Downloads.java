package rw.ac.ur.internlink.web;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class Downloads {
    private Downloads() {
    }

    /**
     * Sends a stored CV with its real type. PDFs, images and text open in the browser;
     * Word, OpenDocument and RTF files download.
     */
    static ResponseEntity<Resource> cv(Resource resource, String name) {
        String stored = resource.getFilename() == null ? "" : resource.getFilename().toLowerCase(Locale.ROOT);
        String ext = stored.contains(".") ? stored.substring(stored.lastIndexOf('.') + 1) : "pdf";
        MediaType type = switch (ext) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "png" -> MediaType.IMAGE_PNG;
            case "jpg" -> MediaType.IMAGE_JPEG;
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "txt" -> new MediaType("text", "plain", StandardCharsets.UTF_8);
            case "doc" -> MediaType.parseMediaType("application/msword");
            case "docx" -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            case "odt" -> MediaType.parseMediaType("application/vnd.oasis.opendocument.text");
            case "rtf" -> MediaType.parseMediaType("application/rtf");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
        boolean inline = switch (ext) {
            case "pdf", "png", "jpg", "webp", "txt" -> true;
            default -> false;
        };
        ContentDisposition cd = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(name, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(type)
                .body(resource);
    }

    static ResponseEntity<byte[]> csv(String body, String name) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body.getBytes(StandardCharsets.UTF_8));
    }
}
