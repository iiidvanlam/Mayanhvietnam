package com.mayanhvietnam.desktop;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

/**
 * Công cụ tự động chụp ảnh màn hình thực tế của ứng dụng Java Swing (FlatLaf) để chèn vào báo cáo DNC.
 */
public final class ScreenshotRunner {
    public static void main(String[] args) throws Exception {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        Path outDir = Path.of("d:/MayAnh/bao_cao/screenshots");
        outDir.toFile().mkdirs();

        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        client.testConnection();

        MainFrame[] frameRef = new MainFrame[1];
        runOnEdt(() -> {
            DesktopApplication.installModernTheme();
            MainFrame frame = new MainFrame(client);
            frame.setSize(1366, 820);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            frameRef[0] = frame;
        });
        Thread.sleep(700);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("01_man_hinh_dang_nhap.png").toFile());

        // 2. Đăng nhập Khách hàng -> Trang chủ, Cửa hàng, Chi tiết sản phẩm
        UserSession customerSession = client.signIn("nguoidung@mayanhvietnam.com", "123456");
        switchSession(frameRef[0], customerSession);
        Thread.sleep(2200);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("02_trang_chu_khach_hang.png").toFile());

        runOnEdt(() -> frameRef[0].navigate("shop"));
        Thread.sleep(2200);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("03_cua_hang_san_pham.png").toFile());

        // Mở Hộp thoại Chi tiết sản phẩm (chọn 1 sản phẩm có ảnh và máy cũ)
        List<Product> activeProducts = client.loadActiveProducts();
        Product featured = activeProducts.stream()
                .filter(p -> p.usedCount > 0 && p.thumbnailUrl != null && !p.thumbnailUrl.isBlank())
                .findFirst()
                .orElse(activeProducts.get(0));
        JDialog[] detailRef = new JDialog[1];
        runOnEdt(() -> {
            ProductDetailDialog dlg = new ProductDetailDialog(frameRef[0], frameRef[0], featured, false, () -> {});
            dlg.setModal(false);
            dlg.setVisible(true);
            detailRef[0] = dlg;
        });
        Thread.sleep(1600);
        captureComponent(detailRef[0].getContentPane(), outDir.resolve("04_chi_tiet_san_pham.png").toFile());
        runOnEdt(() -> detailRef[0].dispose());

        // 3. Đăng nhập Quản trị viên -> Dashboard, POS, Đơn hàng, Kho máy cũ
        UserSession adminSession = client.signIn("admin@mayanhvietnam.com", "123456");
        switchSession(frameRef[0], adminSession);
        Thread.sleep(2000);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("05_dashboard_quan_tri.png").toFile());

        runOnEdt(() -> frameRef[0].navigate("pos"));
        Thread.sleep(1600);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("06_ban_hang_pos.png").toFile());

        runOnEdt(() -> frameRef[0].navigate("orders"));
        Thread.sleep(1600);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("07_quan_ly_don_hang.png").toFile());

        runOnEdt(() -> frameRef[0].navigate("used-units"));
        Thread.sleep(1600);
        captureComponent(frameRef[0].getContentPane(), outDir.resolve("08_quan_ly_may_cu.png").toFile());

        runOnEdt(() -> frameRef[0].dispose());
        System.out.println("Captured all 8 screenshots successfully!");
        System.exit(0);
    }

    private static void switchSession(MainFrame frame, UserSession session) throws Exception {
        runOnEdt(() -> {
            try {
                Field f = MainFrame.class.getDeclaredField("session");
                f.setAccessible(true);
                f.set(frame, session);
                Method m = MainFrame.class.getDeclaredMethod("openWorkspace");
                m.setAccessible(true);
                m.invoke(frame);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private static void captureComponent(Component comp, File outFile) throws Exception {
        runOnEdt(() -> {
            comp.doLayout();
            comp.validate();
            int w = Math.max(1, comp.getWidth());
            int h = Math.max(1, comp.getHeight());
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = img.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            comp.paintAll(g2);
            g2.dispose();
            try {
                ImageIO.write(img, "png", outFile);
                System.out.println("Saved: " + outFile.getName() + " (" + w + "x" + h + ")");
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private static void runOnEdt(Runnable task) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Throwable[] err = new Throwable[1];
        SwingUtilities.invokeLater(() -> {
            try { task.run(); }
            catch (Throwable t) { err[0] = t; }
            finally { latch.countDown(); }
        });
        if (!latch.await(15, TimeUnit.SECONDS)) throw new RuntimeException("EDT timeout");
        if (err[0] != null) throw new RuntimeException(err[0]);
    }
}
