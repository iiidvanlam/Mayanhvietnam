package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * Hộp thoại xác nhận đặt hàng & thanh toán tiền cọc qua mã QR chuyển khoản nội bộ (chạy 100% offline trên MySQL).
 * Khi khách bấm "Xác nhận đã chuyển khoản cọc", hệ thống gọi Stored Procedure sp_confirm_order_deposit trên MySQL,
 * ghi nhận lịch sử vào bảng payment_transactions và tự chuyển trạng thái đơn sang Đã đặt cọc / Đã xác nhận.
 */
final class OrderSuccessDialog extends JDialog {
    private final AppContext ctx;
    private final DatabaseClient.OrderResult order;
    private final boolean usesQrDeposit;
    private final boolean paymentOnly;

    private final JLabel paymentStatusLabel = new JLabel();
    private final JLabel orderStatusLabel = new JLabel();
    private final JLabel txCodeLabel = new JLabel("Chưa ghi nhận");
    private final JLabel noticeLabel = new JLabel();
    private final JButton confirmQrBtn = Ui.primary("Xác nhận đã chuyển khoản cọc (Mô phỏng)");
    private final JButton refreshStatusBtn = new JButton("Kiểm tra trạng thái");
    private String currentPaymentStatus;
    private String currentOrderStatus;
    private String currentTxCode = "";

    OrderSuccessDialog(Component owner, AppContext ctx, DatabaseClient.OrderResult order) {
        this(owner, ctx, order, false);
    }

    OrderSuccessDialog(Component owner, AppContext ctx, DatabaseClient.OrderResult order, boolean paymentOnly) {
        super(SwingUtilities.getWindowAncestor(owner),
                (paymentOnly ? "Thanh toán tiền cọc - " : "Đặt hàng thành công - ") + order.orderCode(),
                ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        this.order = order;
        this.paymentOnly = paymentOnly;
        this.usesQrDeposit = "BANK_TRANSFER".equals(order.paymentMethod()) || "VNPAY".equals(order.paymentMethod());
        this.currentPaymentStatus = order.paymentStatus();
        this.currentOrderStatus = order.status();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(usesQrDeposit ? 820 : 620, usesQrDeposit ? 550 : 430);
        setResizable(false);
        setLocationRelativeTo(owner);
        buildUi();
        refreshStatusUi();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Color.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        Color badgeColor = paymentOnly ? Ui.ORANGE : Ui.GREEN;
        JLabel badge = Ui.pill(paymentOnly ? "●  THANH TOÁN TIỀN CỌC ĐƠN HÀNG" : "●  ĐẶT HÀNG THÀNH CÔNG",
                Ui.blend(badgeColor, Color.WHITE, 0.87), badgeColor);
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel code = new JLabel("Mã đơn hàng: " + order.orderCode());
        code.setForeground(Ui.INK);
        code.setFont(new Font("Segoe UI", Font.BOLD, 20));
        code.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(badge);
        head.add(Box.createVerticalStrut(7));
        head.add(code);
        root.add(head, BorderLayout.NORTH);

        JPanel infoGrid = new JPanel(new GridLayout(7, 2, 8, 8));
        infoGrid.setBackground(new Color(248, 250, 252));
        infoGrid.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        addRow(infoGrid, "Phương thức thanh toán:", Labels.paymentMethod(order.paymentMethod()), Ui.INK, false);
        addRow(infoGrid, "Tổng tiền đơn hàng:", Ui.money(order.totalAmount()), Ui.INK, true);
        addRow(infoGrid, "Tiền cọc quy định:", Ui.money(order.depositAmount()), Ui.ORANGE, true);
        addRow(infoGrid, "Còn lại khi nhận hàng:", Ui.money(order.remainingAmount()), Ui.INK, false);
        addRowLabel(infoGrid, "Trạng thái tiền cọc:", paymentStatusLabel);
        addRowLabel(infoGrid, "Trạng thái đơn hàng:", orderStatusLabel);
        addRowLabel(infoGrid, "Mã giao dịch:", txCodeLabel);

        JPanel leftCol = new JPanel(new BorderLayout(0, 12));
        leftCol.setOpaque(false);
        leftCol.add(infoGrid, BorderLayout.NORTH);
        noticeLabel.setForeground(Ui.MUTED);
        leftCol.add(noticeLabel, BorderLayout.CENTER);

        if (usesQrDeposit) {
            JPanel body = new JPanel(new BorderLayout(18, 0));
            body.setOpaque(false);
            body.add(leftCol, BorderLayout.CENTER);
            body.add(buildQrCard(), BorderLayout.EAST);

            JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            actionBar.setOpaque(false);
            refreshStatusBtn.setFocusPainted(false);
            actionBar.add(confirmQrBtn);
            actionBar.add(refreshStatusBtn);
            leftCol.add(actionBar, BorderLayout.SOUTH);

            confirmQrBtn.addActionListener(e -> confirmQrDepositNow());
            refreshStatusBtn.addActionListener(e -> refreshFromDb());
            root.add(body, BorderLayout.CENTER);
        } else {
            root.add(leftCol, BorderLayout.CENTER);
        }

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        if (ctx.session().isCustomer()) {
            JButton viewOrders = new JButton("Xem đơn hàng của tôi");
            viewOrders.setFocusPainted(false);
            viewOrders.addActionListener(e -> { dispose(); ctx.navigate("my-orders"); });
            footer.add(viewOrders);
        }
        JButton close = new JButton("Đóng");
        close.setFocusPainted(false);
        close.addActionListener(e -> dispose());
        footer.add(close);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private JPanel buildQrCard() {
        Ui.RoundedPanel card = new Ui.RoundedPanel(14, new Color(255, 250, 247), new Color(244, 211, 198));
        card.setPreferredSize(new Dimension(250, 320));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JLabel title = new JLabel("QUÉT MÃ QR ĐẶT CỌC");
        title.setForeground(Ui.ORANGE);
        title.setFont(new Font("Segoe UI", Font.BOLD, 13));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        QrCodeBox qr = new QrCodeBox(order.orderCode() + "|" + order.depositAmount(), 168);
        qr.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel bank = new JLabel("<html><center><b>MB Bank · 0901 234 567</b><br/>"
                + "Chủ TK: MAY ANH VIET NAM<br/>"
                + "Nội dung: <b style='color:#d94b22'>" + order.orderCode() + "</b><br/>"
                + "Số tiền: <b>" + Ui.money(order.depositAmount()) + "</b></center></html>");
        bank.setForeground(Ui.INK);
        bank.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        bank.setAlignmentX(Component.CENTER_ALIGNMENT);

        card.add(title);
        card.add(Box.createVerticalStrut(10));
        card.add(qr);
        card.add(Box.createVerticalStrut(10));
        card.add(bank);
        return card;
    }

    private void confirmQrDepositNow() {
        confirmQrBtn.setEnabled(false);
        ctx.runAsync("Đang ghi nhận thanh toán cọc QR vào MySQL",
                () -> ctx.client().confirmQrDeposit(order.orderCode(), order.paymentAccessToken()),
                res -> {
                    currentPaymentStatus = res.paymentStatus();
                    currentOrderStatus = res.status();
                    currentTxCode = res.transactionCode();
                    refreshStatusUi();
                    ctx.dataChanged();
                    ctx.info("Đã xác nhận thanh toán tiền cọc thành công cho đơn " + order.orderCode()
                            + (currentTxCode.isBlank() ? "!" : " (Mã GD: " + currentTxCode + ")!"));
                    if (ctx.session().isCustomer()) {
                        dispose();
                        ctx.navigate("my-orders");
                    }
                });
    }

    private void refreshFromDb() {
        ctx.runAsync("Đang kiểm tra trạng thái đơn hàng",
                () -> ctx.client().checkOrderDepositStatus(order.orderCode(), order.paymentAccessToken()),
                res -> {
                    currentPaymentStatus = res.paymentStatus();
                    currentOrderStatus = res.status();
                    currentTxCode = res.transactionCode();
                    refreshStatusUi();
                    ctx.setStatus("Trạng thái hiện tại: " + Labels.paymentStatus(currentPaymentStatus));
                });
    }

    private void refreshStatusUi() {
        boolean paid = "deposit_paid".equals(currentPaymentStatus) || "paid".equals(currentPaymentStatus);
        paymentStatusLabel.setText(Labels.paymentStatus(currentPaymentStatus));
        paymentStatusLabel.setForeground(paid ? Ui.GREEN : Ui.ORANGE);
        paymentStatusLabel.setFont(paymentStatusLabel.getFont().deriveFont(Font.BOLD));
        orderStatusLabel.setText(Labels.orderStatus(currentOrderStatus));
        orderStatusLabel.setForeground(Ui.BLUE);
        orderStatusLabel.setFont(orderStatusLabel.getFont().deriveFont(Font.BOLD));
        txCodeLabel.setText(currentTxCode == null || currentTxCode.isBlank() ? "Chưa ghi nhận" : currentTxCode);
        txCodeLabel.setForeground(paid ? Ui.GREEN : Ui.MUTED);

        if (usesQrDeposit) {
            confirmQrBtn.setEnabled(!paid);
            noticeLabel.setText(paid
                    ? "<html><body style='width:375px;color:#228b54'><b>Đã nhận cọc thành công!</b> Giao dịch đã được lưu vào bảng <code>payment_transactions</code> trên MySQL và đơn hàng đã được xác nhận.</body></html>"
                    : "<html><body style='width:375px'>Quét mã QR bên phải để chuyển khoản tiền cọc (chế độ mô phỏng offline). Sau khi chuyển khoản, bấm <b>Xác nhận đã chuyển khoản cọc</b> để hệ thống ghi nhận vào MySQL và kích hoạt đơn hàng ngay lập tức.</body></html>");
        } else {
            noticeLabel.setText("<html><body style='width:530px'>Đơn hàng đã được lưu vào cơ sở dữ liệu MySQL. Nhân viên Máy Ảnh Việt Nam sẽ liên hệ theo số điện thoại của bạn để xác nhận đơn và tiền cọc trước khi giao hàng.</body></html>");
        }
    }

    private static void addRow(JPanel panel, String label, String value, Color valueColor, boolean bold) {
        JLabel v = new JLabel(value);
        v.setForeground(valueColor);
        if (bold) v.setFont(v.getFont().deriveFont(Font.BOLD));
        addRowLabel(panel, label, v);
    }

    private static void addRowLabel(JPanel panel, String label, JLabel value) {
        JLabel k = new JLabel(label);
        k.setForeground(Ui.MUTED);
        value.setHorizontalAlignment(JLabel.RIGHT);
        panel.add(k);
        panel.add(value);
    }

    /** Khung vẽ mã QR chuyển khoản bằng Java2D (dữ liệu tất định theo mã đơn + số tiền, chạy hoàn toàn offline). */
    private static final class QrCodeBox extends JComponent {
        private static final int GRID = 21;
        private final boolean[][] cells = new boolean[GRID][GRID];

        QrCodeBox(String payload, int size) {
            Dimension d = new Dimension(size, size);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
            generatePattern(payload);
        }

        private void generatePattern(String payload) {
            byte[] hash;
            try {
                hash = MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                hash = payload.getBytes(StandardCharsets.UTF_8);
            }
            int bit = 0;
            for (int r = 0; r < GRID; r++) {
                for (int c = 0; c < GRID; c++) {
                    if (isFinderArea(r, c)) continue;
                    int b = hash[(bit / 8) % hash.length] & 0xFF;
                    int shift = bit % 8;
                    cells[r][c] = ((b >> shift) & 1) == 1 || ((r * 3 + c * 7 + b) % 5 == 0);
                    bit++;
                }
            }
            drawFinder(0, 0);
            drawFinder(0, GRID - 7);
            drawFinder(GRID - 7, 0);
        }

        private boolean isFinderArea(int r, int c) {
            return (r < 8 && c < 8) || (r < 8 && c >= GRID - 8) || (r >= GRID - 8 && c < 8);
        }

        private void drawFinder(int top, int left) {
            for (int r = 0; r < 7; r++) {
                for (int c = 0; c < 7; c++) {
                    boolean border = r == 0 || r == 6 || c == 0 || c == 6;
                    boolean center = r >= 2 && r <= 4 && c >= 2 && c <= 4;
                    cells[top + r][left + c] = border || center;
                }
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g.setColor(Color.WHITE);
            g.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g.setColor(new Color(230, 234, 240));
            g.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);

            int pad = 12;
            int cell = Math.max(2, (Math.min(w, h) - pad * 2) / GRID);
            int offsetX = (w - cell * GRID) / 2;
            int offsetY = (h - cell * GRID) / 2;
            g.setColor(new Color(20, 28, 40));
            for (int r = 0; r < GRID; r++) {
                for (int c = 0; c < GRID; c++) {
                    if (cells[r][c]) {
                        g.fillRect(offsetX + c * cell, offsetY + r * cell, cell, cell);
                    }
                }
            }
            // Chấm thương hiệu cam giữa mã QR
            int mid = cell * 3;
            g.setColor(Color.WHITE);
            g.fillRoundRect((w - mid - 4) / 2, (h - mid - 4) / 2, mid + 4, mid + 4, 6, 6);
            g.setColor(Ui.ORANGE);
            g.fillRoundRect((w - mid) / 2, (h - mid) / 2, mid, mid, 5, 5);
            g.dispose();
        }
    }
}
