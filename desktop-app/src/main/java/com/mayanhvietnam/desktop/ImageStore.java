package com.mayanhvietnam.desktop;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/**
 * Bộ tải và lưu đệm (cache) ảnh sản phẩm bất đồng bộ (hỗ trợ JPG, PNG, WebP qua TwelveMonkeys ImageIO).
 * Ảnh được tải ở luồng nền, thu phóng mượt theo tỉ lệ và cập nhật lại giao diện trên Swing EDT.
 */
final class ImageStore {
    private static final int MAX_DECODED_EDGE = 480;
    private static final int MAX_RAW_ENTRIES = 64;
    private static final int MAX_ICON_ENTRIES = 128;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "image-loader");
        thread.setDaemon(true);
        return thread;
    });
    private static final BufferedImage FAILED = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
    private static final Map<String, BufferedImage> RAW_CACHE = lruMap(MAX_RAW_ENTRIES);
    private static final Map<String, ImageIcon> ICON_CACHE = lruMap(MAX_ICON_ENTRIES);
    private static final Map<String, List<Consumer<BufferedImage>>> IN_FLIGHT = new ConcurrentHashMap<>();

    private static <V> Map<String, V> lruMap(int maxEntries) {
        return Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<String, V> eldest) {
                return size() > maxEntries;
            }
        });
    }

    private ImageStore() {}

    /** Tải ảnh gốc theo URL; gọi callback trên Swing EDT (trả về null nếu không tải được). */
    static void load(String url, Consumer<BufferedImage> onReady) {
        if (url == null || url.isBlank()) {
            SwingUtilities.invokeLater(() -> onReady.accept(null));
            return;
        }
        BufferedImage cached = RAW_CACHE.get(url);
        if (cached != null) {
            BufferedImage result = cached == FAILED ? null : cached;
            SwingUtilities.invokeLater(() -> onReady.accept(result));
            return;
        }
        List<Consumer<BufferedImage>> waiters = IN_FLIGHT.computeIfAbsent(url, k -> new CopyOnWriteArrayList<>());
        boolean first = waiters.isEmpty();
        waiters.add(onReady);
        if (!first) return;

        POOL.submit(() -> {
            BufferedImage decoded = fetch(url);
            RAW_CACHE.put(url, decoded == null ? FAILED : decoded);
            List<Consumer<BufferedImage>> callbacks = IN_FLIGHT.remove(url);
            if (callbacks != null) {
                SwingUtilities.invokeLater(() -> {
                    for (Consumer<BufferedImage> cb : callbacks) cb.accept(decoded);
                });
            }
        });
    }

    /** Lấy nhanh icon thu nhỏ đã cache cho ô bảng; nếu chưa tải thì kích hoạt tải nền và gọi onLoaded để repaint. */
    static ImageIcon tableThumb(String url, int size, Runnable onLoaded) {
        if (url == null || url.isBlank()) return placeholderIcon(size);
        String key = url + "@" + size;
        ImageIcon existing = ICON_CACHE.get(key);
        if (existing != null) return existing;
        BufferedImage raw = RAW_CACHE.get(url);
        if (raw != null) {
            ImageIcon icon = raw == FAILED ? placeholderIcon(size) : new ImageIcon(fitContain(raw, size, size, Color.WHITE));
            ICON_CACHE.put(key, icon);
            return icon;
        }
        load(url, img -> {
            ICON_CACHE.put(key, img == null ? placeholderIcon(size) : new ImageIcon(fitContain(img, size, size, Color.WHITE)));
            if (onLoaded != null) onLoaded.run();
        });
        return placeholderIcon(size);
    }

    static BufferedImage fitContain(BufferedImage src, int width, int height, Color bg) {
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (bg != null) {
            g.setColor(bg);
            g.fillRoundRect(0, 0, width, height, 8, 8);
        }
        int pad = Math.max(2, Math.min(width, height) / 16);
        int availW = Math.max(1, width - pad * 2);
        int availH = Math.max(1, height - pad * 2);
        double scale = Math.min((double) availW / src.getWidth(), (double) availH / src.getHeight());
        int drawW = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int drawH = Math.max(1, (int) Math.round(src.getHeight() * scale));
        int x = (width - drawW) / 2;
        int y = (height - drawH) / 2;
        g.drawImage(src, x, y, drawW, drawH, null);
        g.dispose();
        return canvas;
    }

    private static ImageIcon placeholderIcon(int size) {
        String key = "_placeholder@" + size;
        return ICON_CACHE.computeIfAbsent(key, k -> {
            BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(243, 245, 248));
            g.fillRoundRect(0, 0, size, size, 8, 8);
            g.setColor(new Color(185, 194, 204));
            int w = size / 2;
            int h = (int) (w * 0.72);
            int x = (size - w) / 2;
            int y = (size - h) / 2 + 1;
            g.drawRoundRect(x, y, w, h, 4, 4);
            int r = Math.max(3, h / 3);
            g.drawOval(size / 2 - r, y + (h - r * 2) / 2, r * 2, r * 2);
            g.dispose();
            return new ImageIcon(img);
        });
    }

    private static BufferedImage fetch(String url) {
        try {
            // Ưu tiên nạp ảnh trực tiếp từ thư mục cục bộ desktop-app/assets/images/ (chạy 100% offline)
            java.nio.file.Path localFile = DatabaseConfig.resolveAssetPath(url);
            if (localFile != null) {
                BufferedImage raw = ImageIO.read(localFile.toFile());
                return raw == null ? null : downscaleIfLarge(raw);
            }
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                return null;
            }
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "MayAnhVietNam-Desktop/1.0")
                    .GET()
                    .build();
            HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() < 200 || res.statusCode() >= 300 || res.body() == null || res.body().length == 0) {
                return null;
            }
            BufferedImage raw = ImageIO.read(new ByteArrayInputStream(res.body()));
            return raw == null ? null : downscaleIfLarge(raw);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Thu nhỏ ảnh ngay sau khi giải mã để tránh chiếm RAM lớn với các ảnh 1000x1000+. */
    private static BufferedImage downscaleIfLarge(BufferedImage src) {
        int max = Math.max(src.getWidth(), src.getHeight());
        if (max <= MAX_DECODED_EDGE) return src;
        double scale = (double) MAX_DECODED_EDGE / max;
        int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(src.getHeight() * scale));
        BufferedImage resized = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = resized.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        src.flush();
        return resized;
    }

    /** Thành phần hiển thị ảnh sản phẩm bo góc, tự động canh tỉ lệ và vẽ khung chờ khi đang tải. */
    static final class ImageBox extends JComponent {
        private String currentUrl;
        private BufferedImage image;
        private boolean loading;

        ImageBox(int width, int height) {
            Dimension size = new Dimension(width, height);
            setPreferredSize(size);
            setMinimumSize(size);
            setOpaque(false);
        }

        void setUrl(String url) {
            if (url != null && url.equals(currentUrl)) return;
            currentUrl = url;
            image = null;
            loading = url != null && !url.isBlank();
            repaint();
            if (!loading) return;
            String requested = url;
            ImageStore.load(requested, decoded -> {
                if (!requested.equals(currentUrl)) return;
                image = decoded;
                loading = false;
                repaint();
            });
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            int w = getWidth();
            int h = getHeight();
            g.setColor(new Color(249, 250, 252));
            g.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);

            if (image != null) {
                int pad = Math.max(8, Math.min(w, h) / 16);
                int availW = Math.max(1, w - pad * 2);
                int availH = Math.max(1, h - pad * 2);
                double scale = Math.min((double) availW / image.getWidth(), (double) availH / image.getHeight());
                int drawW = Math.max(1, (int) Math.round(image.getWidth() * scale));
                int drawH = Math.max(1, (int) Math.round(image.getHeight() * scale));
                int x = (w - drawW) / 2;
                int y = (h - drawH) / 2;
                g.setColor(Color.WHITE);
                g.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);
                g.drawImage(image, x, y, drawW, drawH, null);
            } else {
                g.setColor(new Color(156, 168, 182));
                g.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                String text = loading ? "Đang tải ảnh..." : "Chưa có ảnh";
                FontMetrics fm = g.getFontMetrics();
                g.drawString(text, (w - fm.stringWidth(text)) / 2, (h + fm.getAscent()) / 2 - 2);
            }
            g.setColor(new Color(236, 240, 245));
            g.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
            g.dispose();
        }
    }
}
