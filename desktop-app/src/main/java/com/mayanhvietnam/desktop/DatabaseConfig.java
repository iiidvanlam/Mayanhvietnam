package com.mayanhvietnam.desktop;

import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Cấu hình kết nối MySQL (JDBC) và thư mục ảnh cục bộ.
 * Tự động tìm local.properties từ thư mục làm việc hiện tại hoặc từ vị trí file JAR.
 */
public record DatabaseConfig(String host, int port, String database, String user, String password, Path assetsBaseDir) {
    private static volatile Path sharedAssetsBaseDir;

    public static DatabaseConfig load() throws IOException {
        Properties properties = new Properties();
        Path configFile = findFileUpward("local.properties");
        if (configFile != null) {
            try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }

        String host = firstNonBlank(System.getenv("DB_HOST"), properties.getProperty("DB_HOST"), "127.0.0.1");
        String portRaw = firstNonBlank(System.getenv("DB_PORT"), properties.getProperty("DB_PORT"), "3307");
        int port;
        try {
            port = Integer.parseInt(portRaw);
        } catch (NumberFormatException e) {
            throw new IOException("DB_PORT trong local.properties không hợp lệ: " + portRaw);
        }
        String database = firstNonBlank(System.getenv("DB_NAME"), properties.getProperty("DB_NAME"), "mayanh_vietnam");
        String user = firstNonBlank(System.getenv("DB_USER"), properties.getProperty("DB_USER"), "root");
        String password = firstNonNull(System.getenv("DB_PASSWORD"), properties.getProperty("DB_PASSWORD"), "");

        String customImages = firstNonBlank(System.getenv("ASSETS_BASE_DIR"), properties.getProperty("ASSETS_BASE_DIR"), "");
        Path assetsBase = customImages.isBlank() ? findAssetsBaseDir() : Path.of(customImages).toAbsolutePath();
        sharedAssetsBaseDir = assetsBase;
        return new DatabaseConfig(host, port, database, user, password, assetsBase);
    }

    public record SmtpConfig(String host, int port, String email, String appPassword, String fromName) {
        public boolean isConfigured() {
            return email != null && !email.isBlank() && appPassword != null && !cleanAppPassword().isBlank();
        }

        public String cleanAppPassword() {
            return appPassword == null ? "" : appPassword.replaceAll("\\s+", "");
        }
    }

    /** Đọc lại cấu hình Gmail SMTP trực tiếp từ local.properties (không cần khởi động lại app sau khi sửa file). */
    public static SmtpConfig loadSmtpConfig() throws IOException {
        Properties properties = new Properties();
        Path configFile = findFileUpward("local.properties");
        if (configFile != null) {
            try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
        String smtpHost = firstNonBlank(System.getenv("SMTP_HOST"), properties.getProperty("SMTP_HOST"), "smtp.gmail.com");
        String smtpPortRaw = firstNonBlank(System.getenv("SMTP_PORT"), properties.getProperty("SMTP_PORT"), "587");
        int smtpPort = 587;
        try {
            smtpPort = Integer.parseInt(smtpPortRaw);
        } catch (NumberFormatException ignored) {
            // Giữ cổng chuẩn 587 nếu nhập sai định dạng.
        }
        String smtpEmail = firstNonNull(System.getenv("SMTP_EMAIL"), properties.getProperty("SMTP_EMAIL"), "");
        String smtpPass = firstNonNull(System.getenv("SMTP_APP_PASSWORD"), properties.getProperty("SMTP_APP_PASSWORD"), "");
        String fromName = firstNonBlank(System.getenv("SMTP_FROM_NAME"), properties.getProperty("SMTP_FROM_NAME"), "Máy Ảnh Việt Nam");
        return new SmtpConfig(smtpHost, smtpPort, smtpEmail, smtpPass, fromName);
    }

    public String jdbcUrl() {
        return "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Ho_Chi_Minh"
                + "&useSSL=false&allowPublicKeyRetrieval=true";
    }

    public Path uploadsDir() {
        return assetsBaseDir.resolve("assets").resolve("images").resolve("uploads");
    }

    /** Giải quyết đường dẫn tương đối (vd: assets/images/img_xxx.webp) sang file thật trên đĩa. */
    public static Path resolveAssetPath(String pathOrUrl) {
        if (pathOrUrl == null || pathOrUrl.isBlank()) return null;
        String clean = pathOrUrl.trim();
        if (clean.startsWith("http://") || clean.startsWith("https://")) return null;
        Path direct = Path.of(clean);
        if (direct.isAbsolute() && Files.isRegularFile(direct)) return direct;

        Path base = sharedAssetsBaseDir != null ? sharedAssetsBaseDir : findAssetsBaseDir();
        if (base != null) {
            Path candidate = base.resolve(clean);
            if (Files.isRegularFile(candidate)) return candidate;
            if (!clean.startsWith("assets/") && !clean.startsWith("assets\\")) {
                Path underImages = base.resolve("assets").resolve("images").resolve(clean);
                if (Files.isRegularFile(underImages)) return underImages;
            }
        }
        return Files.isRegularFile(direct) ? direct : null;
    }

    private static Path findFileUpward(String fileName) {
        for (Path start : searchRoots()) {
            Path cur = start;
            for (int i = 0; i < 6 && cur != null; i++, cur = cur.getParent()) {
                Path candidate = cur.resolve(fileName);
                if (Files.isRegularFile(candidate)) return candidate;
            }
        }
        return null;
    }

    private static Path findAssetsBaseDir() {
        for (Path start : searchRoots()) {
            Path cur = start;
            for (int i = 0; i < 6 && cur != null; i++, cur = cur.getParent()) {
                if (Files.isDirectory(cur.resolve("assets").resolve("images"))) return cur;
                Path sub = cur.resolve("desktop-app");
                if (Files.isDirectory(sub.resolve("assets").resolve("images"))) return sub;
            }
        }
        Path fallback = Path.of("").toAbsolutePath();
        return Files.isDirectory(fallback.resolve("desktop-app")) ? fallback.resolve("desktop-app") : fallback;
    }

    private static List<Path> searchRoots() {
        List<Path> roots = new ArrayList<>();
        roots.add(Path.of("").toAbsolutePath());
        try {
            Path codeLoc = Path.of(DatabaseConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            roots.add(Files.isDirectory(codeLoc) ? codeLoc : codeLoc.getParent());
        } catch (URISyntaxException | RuntimeException ignored) {
            // Bỏ qua nếu không lấy được vị trí JAR.
        }
        return roots;
    }

    private static String firstNonBlank(String first, String second, String fallback) {
        if (first != null && !first.isBlank()) return first.trim();
        if (second != null && !second.isBlank()) return second.trim();
        return fallback;
    }

    private static String firstNonNull(String first, String second, String fallback) {
        if (first != null) return first.trim();
        if (second != null) return second.trim();
        return fallback;
    }
}
