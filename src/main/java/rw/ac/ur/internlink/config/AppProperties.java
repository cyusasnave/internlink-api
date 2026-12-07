package rw.ac.ur.internlink.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String frontendUrl,
        Jwt jwt,
        Cors cors,
        Uploads uploads,
        Mail mail,
        Admin admin,
        Seed seed
) {
    public record Jwt(String secret, long expirationMs) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Uploads(String dir) {}

    public record Mail(boolean enabled, String from) {}

    public record Admin(String email, String password, String name) {}

    public record Seed(boolean demo) {}
}
