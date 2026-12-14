package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/**
 * Hộp thoại Quên mật khẩu & Đặt lại mật khẩu 2 bước gửi mã OTP thật qua Gmail SMTP:
 * Bước 1: Nhập email đã đăng ký -> sinh mã OTP 6 chữ số (lưu PBKDF2 vào bảng password_resets) và gửi tới hộp thư Gmail.
 * Bước 2: Nhập mã OTP nhận từ Gmail + Mật khẩu mới -> cập nhật users.password_hash trong Transaction MySQL.
 */
final class ForgotPasswordDialog extends JDialog {
    private final DatabaseClient client;
    private final Consumer<String> onSuccessEmail;
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);

    private final JLabel stepBadge = Ui.pill("BƯỚC 1 / 2 · NHẬP EMAIL TÀI KHOẢN", new Color(255, 241, 235), Ui.ORANGE);
    private final JTextField emailField = new JTextField();
    private final JButton sendOtpBtn = Ui.primary("Gửi mã OTP qua Gmail");

    private final JLabel otpBanner = new JLabel();
    private final JTextField otpField = new JTextField();
    private final JPasswordField newPassField = new JPasswordField();
    private final JPasswordField confirmPassField = new JPasswordField();
    private final JButton resendBtn = new JButton("Gửi lại mã");
    private final JButton resetBtn = Ui.primary("Đặt lại mật khẩu");
    private final JButton backBtn = new JButton("← Quay lại");
    private String verifiedEmail = "";

    ForgotPasswordDialog(Window owner, DatabaseClient client, String initialEmail, Consumer<String> onSuccessEmail) {
        super(owner, "Quên mật khẩu & Đặt lại mật khẩu", ModalityType.APPLICATION_MODAL);
        this.client = client;
        this.onSuccessEmail = onSuccessEmail;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(580, 560);
        setResizable(false);
        setLocationRelativeTo(owner);

        if (initialEmail != null && !initialEmail.isBlank()) {
            emailField.setText(initialEmail.trim());
        }
        buildUi();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Color.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 28, 20, 28));

        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        stepBadge.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = new JLabel("Khôi phục mật khẩu tài khoản");
        title.setForeground(Ui.INK);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitle = new JLabel("<html><body style='width:390px'>Nhập địa chỉ email đã đăng ký để nhận mã OTP 6 chữ số gửi trực tiếp về hộp thư Gmail (hiệu lực 5 phút, tối đa 5 lần nhập sai).</body></html>");
        subtitle.setForeground(Ui.MUTED);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(stepBadge);
        head.add(Box.createVerticalStrut(10));
        head.add(title);
        head.add(Box.createVerticalStrut(4));
        head.add(subtitle);
        root.add(head, BorderLayout.NORTH);

        body.setOpaque(false);
        body.add(buildStep1(), "step1");
        body.add(buildStep2(), "step2");
        root.add(body, BorderLayout.CENTER);

        setContentPane(root);
        cards.show(body, "step1");
    }

    private JPanel buildStep1() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        Ui.styleField(emailField);
        Ui.placeholder(emailField, "VD: tenban@gmail.com");

        GridBagConstraints c = gbc();
        c.gridy = 0; c.insets = new Insets(6, 0, 22, 0);
        p.add(labelAbove("Email tài khoản *", emailField, 42), c);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        JButton cancel = new JButton("Hủy");
        cancel.setFocusPainted(false);
        cancel.addActionListener(e -> dispose());
        sendOtpBtn.setPreferredSize(new Dimension(205, 40));
        footer.add(cancel);
        footer.add(sendOtpBtn);
        c.gridy = 1; c.insets = new Insets(4, 0, 0, 0);
        p.add(footer, c);

        sendOtpBtn.addActionListener(e -> requestOtp(emailField.getText().trim(), false));
        emailField.addActionListener(e -> requestOtp(emailField.getText().trim(), false));
        return p;
    }

    private JPanel buildStep2() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        Ui.styleField(otpField);
        Ui.placeholder(otpField, "Nhập mã OTP 6 chữ số từ Gmail");
        Ui.styleField(newPassField);
        Ui.placeholder(newPassField, "Mật khẩu mới (tối thiểu 6 ký tự)");
        newPassField.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");
        Ui.styleField(confirmPassField);
        Ui.placeholder(confirmPassField, "Nhập lại mật khẩu mới");
        confirmPassField.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        Ui.RoundedPanel banner = new Ui.RoundedPanel(10, new Color(238, 249, 243), new Color(187, 232, 206));
        banner.setLayout(new BorderLayout());
        banner.setBorder(BorderFactory.createEmptyBorder(12, 14, 14, 14));
        otpBanner.setForeground(new Color(22, 101, 52));
        otpBanner.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        banner.add(otpBanner, BorderLayout.CENTER);

        GridBagConstraints c = gbc();
        c.gridy = 0; c.insets = new Insets(2, 0, 10, 0);
        p.add(banner, c);
        c.gridy = 1; c.insets = new Insets(2, 0, 8, 0);
        p.add(labelAbove("Mã OTP xác thực (6 chữ số) *", otpField, 38), c);
        c.gridy = 2; c.insets = new Insets(2, 0, 8, 0);
        p.add(labelAbove("Mật khẩu mới *", newPassField, 38), c);
        c.gridy = 3; c.insets = new Insets(2, 0, 12, 0);
        p.add(labelAbove("Nhập lại mật khẩu mới *", confirmPassField, 38), c);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        backBtn.setFocusPainted(false);
        backBtn.addActionListener(e -> {
            stepBadge.setText("BƯỚC 1 / 2 · NHẬP EMAIL TÀI KHOẢN");
            cards.show(body, "step1");
        });
        resendBtn.setFocusPainted(false);
        resendBtn.addActionListener(e -> requestOtp(verifiedEmail, true));
        resetBtn.setPreferredSize(new Dimension(170, 40));
        footer.add(backBtn);
        footer.add(resendBtn);
        footer.add(resetBtn);
        c.gridy = 4; c.insets = new Insets(4, 0, 0, 0);
        p.add(footer, c);

        resetBtn.addActionListener(e -> submitReset());
        confirmPassField.addActionListener(e -> submitReset());
        return p;
    }

    private void requestOtp(String email, boolean isResend) {
        if (email.isEmpty() || !email.contains("@") || !email.contains(".")) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập địa chỉ email hợp lệ đã đăng ký.", "Thiếu thông tin", JOptionPane.WARNING_MESSAGE);
            return;
        }
        sendOtpBtn.setEnabled(false);
        resendBtn.setEnabled(false);
        if (isResend) resendBtn.setText("Đang gửi...");
        else sendOtpBtn.setText("Đang gửi email...");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<DatabaseClient.PasswordResetDelivery, Void>() {
            @Override protected DatabaseClient.PasswordResetDelivery doInBackground() throws Exception {
                return client.sendPasswordResetOtpEmail(email);
            }
            @Override protected void done() {
                sendOtpBtn.setEnabled(true);
                resendBtn.setEnabled(true);
                sendOtpBtn.setText("Gửi mã OTP qua Gmail");
                resendBtn.setText("Gửi lại mã");
                setCursor(Cursor.getDefaultCursor());
                try {
                    DatabaseClient.PasswordResetDelivery res = get();
                    verifiedEmail = res.email();
                    otpBanner.setText("<html><body style='width:385px;line-height:1.35'><b>Đã gửi mã OTP 6 chữ số đến Gmail:</b> "
                            + "<b>" + res.email() + "</b><br/>"
                            + "Vui lòng kiểm tra Hộp thư đến (hoặc mục Thư rác/Spam). Hiệu lực " + res.expiresInMinutes() + " phút.</body></html>");
                    otpField.setText("");
                    if (!isResend) {
                        newPassField.setText("");
                        confirmPassField.setText("");
                        stepBadge.setText("BƯỚC 2 / 2 · NHẬP OTP TỪ GMAIL & ĐẶT MẬT KHẨU MỚI");
                        cards.show(body, "step2");
                    } else {
                        JOptionPane.showMessageDialog(ForgotPasswordDialog.this,
                                "Đã gửi lại mã OTP mới đến Gmail " + res.email() + ".",
                                "Đã gửi lại mã", JOptionPane.INFORMATION_MESSAGE);
                    }
                    otpField.requestFocusInWindow();
                } catch (Exception err) {
                    Throwable cause = err.getCause() != null ? err.getCause() : err;
                    JOptionPane.showMessageDialog(ForgotPasswordDialog.this, cause.getMessage(), "Không thể gửi mã OTP", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void submitReset() {
        String otp = otpField.getText().trim();
        char[] p1 = newPassField.getPassword();
        char[] p2 = confirmPassField.getPassword();
        String pass = new String(p1);
        String confirm = new String(p2);
        Arrays.fill(p1, '\0');
        Arrays.fill(p2, '\0');

        if (!otp.matches("\\d{6}")) {
            JOptionPane.showMessageDialog(this, "Mã OTP phải gồm đúng 6 chữ số.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (pass.length() < 6) {
            JOptionPane.showMessageDialog(this, "Mật khẩu mới cần tối thiểu 6 ký tự.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!pass.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Mật khẩu nhập lại không khớp.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
            return;
        }

        resetBtn.setEnabled(false);
        resetBtn.setText("Đang cập nhật...");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                client.resetPasswordWithOtp(verifiedEmail, otp, pass);
                return null;
            }
            @Override protected void done() {
                resetBtn.setEnabled(true);
                resetBtn.setText("Đặt lại mật khẩu");
                setCursor(Cursor.getDefaultCursor());
                try {
                    get();
                    JOptionPane.showMessageDialog(ForgotPasswordDialog.this,
                            "Đặt lại mật khẩu thành công cho tài khoản " + verifiedEmail + "!\nBạn có thể đăng nhập bằng mật khẩu mới ngay bây giờ.",
                            "Thành công", JOptionPane.INFORMATION_MESSAGE);
                    if (onSuccessEmail != null) onSuccessEmail.accept(verifiedEmail);
                    dispose();
                } catch (Exception err) {
                    Throwable cause = err.getCause() != null ? err.getCause() : err;
                    JOptionPane.showMessageDialog(ForgotPasswordDialog.this, cause.getMessage(), "Đặt lại mật khẩu thất bại", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private static GridBagConstraints gbc() {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        return c;
    }

    private static JPanel labelAbove(String text, JComponent field, int height) {
        JPanel p = new JPanel(new BorderLayout(0, 5));
        p.setOpaque(false);
        JLabel label = new JLabel(text);
        label.setForeground(Ui.INK);
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        field.setPreferredSize(new Dimension(420, height));
        p.add(label, BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }
}
