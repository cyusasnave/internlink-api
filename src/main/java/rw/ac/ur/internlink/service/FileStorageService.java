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

    public String storeCv(Long studentId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("file_missing", "Choose a PDF file to upload.");
        }
        if (file.getSize() > MAX_CV_BYTES) {
            throw ApiException.badRequest("file_too_large", "CVs can be up to 5 MB. Yours is "
                    + (file.getSize() / (1024 * 1024)) + " MB.");
        }
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(5);
            if (head.length < 4 || head[0] != '%' || head[1] != 'P' || head[2] != 'D' || head[3] != 'F') {
                throw ApiException.badRequest("file_type", "Upload your CV as a PDF.");
            }
        } catch (IOException e) {
            throw ApiException.badRequest("file_unreadable", "That file could not be read. Try again.");
        }
        String name = "cv/" + studentId + "-" + UUID.randomUUID() + ".pdf";
        write(file, name);
        return name;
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
