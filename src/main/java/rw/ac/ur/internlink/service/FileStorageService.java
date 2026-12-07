package rw.ac.ur.internlink.service;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import rw.ac.ur.internlink.config.AppProperties;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;

/** Keeps CVs and logos on the server's disk under UPLOAD_DIR. */
@Service
public class FileStorageService {

    public static final long MAX_CV_BYTES = 5L * 1024 * 1024;
    public static final long MAX_LOGO_BYTES = 2L * 1024 * 1024;

    private final Path root;

    public FileStorageService(AppProperties props) {
        this.root = Path.of(props.uploads().dir()).toAbsolutePath().normalize();
    }

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(root.resolve("cv"));
        Files.createDirectories(root.resolve("logos"));
    }

    /** CV formats people actually have. The file's first bytes must match its extension. */
    public static final String CV_FORMATS = "PDF, Word (DOC or DOCX), OpenDocument (ODT), RTF, text, or an image (PNG, JPG, WebP)";

    public String storeCv(Long studentId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("file_missing", "Choose a file to upload.");
        }
        if (file.getSize() > MAX_CV_BYTES) {
            throw ApiException.badRequest("file_too_large", "CVs can be up to 5 MB. Yours is "
                    + (file.getSize() / (1024 * 1024)) + " MB.");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (ext.equals("jpeg")) ext = "jpg";
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(512);
        } catch (IOException e) {
            throw ApiException.badRequest("file_unreadable", "That file could not be read. Try again.");
        }
        if (!cvContentMatches(ext, head)) {
            throw ApiException.badRequest("file_type", "Upload your CV as " + CV_FORMATS + ".");
        }
        String name = "cv/" + studentId + "-" + UUID.randomUUID() + "." + ext;
        write(file, name);
        return name;
    }

    static boolean cvContentMatches(String ext, byte[] h) {
        return switch (ext) {
            case "pdf" -> starts(h, "%PDF".getBytes());
            case "docx", "odt" -> starts(h, new byte[] {'P', 'K', 3, 4});
            case "doc" -> starts(h, new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0});
            case "rtf" -> starts(h, "{\\rtf".getBytes());
            case "png" -> starts(h, new byte[] {(byte) 0x89, 'P', 'N', 'G'});
            case "jpg" -> starts(h, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            case "webp" -> h.length >= 12 && starts(h, "RIFF".getBytes()) && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            case "txt" -> isText(h);
            default -> false;
        };
    }

    private static boolean starts(byte[] h, byte[] prefix) {
        if (h.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (h[i] != prefix[i]) return false;
        }
        return true;
    }

    private static boolean isText(byte[] h) {
        for (byte b : h) {
            if (b == 0) return false;
        }
        return h.length > 0;
    }

    public String storeLogo(Long companyId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("file_missing", "Choose an image to upload.");
        }
        if (file.getSize() > MAX_LOGO_BYTES) {
            throw ApiException.badRequest("file_too_large", "Logos can be up to 2 MB.");
        }
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String ext = switch (type) {
            case "image/png" -> "png";
            case "image/jpeg", "image/jpg" -> "jpg";
            case "image/webp" -> "webp";
            default -> throw ApiException.badRequest("file_type", "Upload the logo as PNG, JPG or WebP.");
        };
        String name = "logos/" + companyId + "-" + UUID.randomUUID() + "." + ext;
        write(file, name);
        return name;
    }

    /** Writes raw bytes; used by the demo seeder. */
    public String storeBytes(String relativeName, byte[] bytes) {
        Path target = resolve(relativeName);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new IllegalStateException("Could not write " + relativeName, e);
        }
        return relativeName;
    }

    public Resource load(String relativeName) {
        Path path = resolve(relativeName);
        if (!Files.isRegularFile(path)) {
            throw ApiException.notFound("That file is no longer available.");
        }
        return new PathResource(path);
    }

    public void delete(String relativeName) {
        if (relativeName == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativeName));
        } catch (IOException ignored) {
            // A leftover file does no harm.
        }
    }

    private void write(MultipartFile file, String relativeName) {
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, resolve(relativeName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store upload", e);
        }
    }

    private Path resolve(String relativeName) {
        Path path = root.resolve(relativeName).normalize();
        if (!path.startsWith(root)) {
            throw ApiException.badRequest("bad_path", "That file name is not allowed.");
        }
        return path;
    }
}
