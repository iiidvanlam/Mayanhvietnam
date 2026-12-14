package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/** Cửa sổ chính: giao diện đăng nhập chia đôi hiện đại, sidebar Obsidian và phân luồng 4 chế độ truy cập. */
public final class MainFrame extends JFrame implements AppContext {
    private static final Color NAV_BG = new Color(20, 26, 36);
    private static final Color NAV_ACTIVE = new Color(34, 45, 61);
    private static final Color NAV_TEXT = new Color(188, 199, 214);
    private static final Color NAV_SECTION = new Color(108, 124, 144);

    private final DatabaseClient client;
    private final StoreState store = new StoreState();
    private final CardLayout rootCards = new CardLayout();
    private final JPanel root = new JPanel(rootCards);
    private final CardLayout contentCards = new CardLayout();
    private final JPanel content = new JPanel(contentCards);
    private final Map<String, FeaturePanel> panels = new LinkedHashMap<>();
    private final Map<String, Ui.FlatButton> navButtons = new LinkedHashMap<>();
    private final JLabel status = new JLabel("Sẵn sàng");

    private JLabel userNameLabel;
    private JLabel userEmailLabel;
    private JButton compareButton;
    private ShopPanel shopPanel;
    private UserSession session;
    private String currentPanel;
    private int runningTasks;
    private long sessionGeneration;

    MainFrame(DatabaseClient client) {
        super("Máy Ảnh Việt Nam | Phần mềm Desktop");
        this.client = client;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1220, 740));
        setSize(1366, 820);
        setLocationRelativeTo(null);
        root.add(createAuthView(), "auth");
        setContentPane(root);
    }

    // ------------------------------------------------------------------ Đăng nhập chia đôi hiện đại

    private JPanel createAuthView() {
        JPanel page = new JPanel(new GridBagLayout());
        page.setBackground(new Color(235, 239, 245));

        Ui.RoundedPanel shell = new Ui.RoundedPanel(18, Color.WHITE, new Color(216, 223, 233));
        shell.setLayout(new BorderLayout());
        shell.setPreferredSize(new Dimension(920, 595));

        // Bên trái: Tấm giới thiệu thương hiệu tông tối Obsidian có họa tiết ống kính
        JPanel leftShowcase = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g.setPaint(new GradientPaint(0, 0, new Color(18, 24, 34), w, h, new Color(34, 46, 66)));
                g.fillRoundRect(0, 0, w + 18, h, 18, 18);

                // Họa tiết vòng tròn khẩu độ ống kính tinh tế ở góc dưới phải
                g.setColor(new Color(232, 86, 42, 34));
                g.setStroke(new BasicStroke(2f));
                g.drawOval(w - 190, h - 190, 260, 260);
                g.setColor(new Color(255, 255, 255, 18));
                g.drawOval(w - 150, h - 150, 180, 180);
                g.drawOval(w - 115, h - 115, 110, 110);
                g.setColor(new Color(232, 86, 42, 22));
                g.fillOval(w - 88, h - 88, 56, 56);
                g.dispose();
            }
        };
        leftShowcase.setOpaque(false);
        leftShowcase.setPreferredSize(new Dimension(415, 595));
        leftShowcase.setLayout(new BoxLayout(leftShowcase, BoxLayout.Y_AXIS));
        leftShowcase.setBorder(BorderFactory.createEmptyBorder(44, 36, 36, 32));

        JPanel logoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        logoRow.setOpaque(false);
        logoRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        logoRow.setMaximumSize(new Dimension(350, 40));
        logoRow.add(cameraLogoIcon(34));
        JLabel brandName = new JLabel("MÁY ẢNH VIỆT NAM");
        brandName.setForeground(Color.WHITE);
        brandName.setFont(new Font("Segoe UI", Font.BOLD, 16));
        logoRow.add(brandName);

        JLabel heroHeading = new JLabel("<html><body style='width:255px'>Hệ thống Cửa hàng &amp; Quản lý Thiết bị Nhiếp ảnh</body></html>");
        heroHeading.setForeground(Color.WHITE);
        heroHeading.setFont(new Font("Segoe UI", Font.BOLD, 23));
        heroHeading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel heroSub = new JLabel("<html><body style='width:265px'>Ứng dụng desktop thuần Java 17 kết nối trực tiếp cơ sở dữ liệu MySQL qua JDBC (chạy 100% offline).</body></html>");
        heroSub.setForeground(new Color(172, 186, 204));
        heroSub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        heroSub.setAlignmentX(Component.LEFT_ALIGNMENT);

        leftShowcase.add(logoRow);
        leftShowcase.add(Box.createVerticalStrut(32));
        leftShowcase.add(heroHeading);
        leftShowcase.add(Box.createVerticalStrut(12));
        leftShowcase.add(heroSub);
        leftShowcase.add(Box.createVerticalStrut(32));
        leftShowcase.add(featureBullet("77+ Máy ảnh, Ống kính & Studio", "Đầy đủ ảnh thật, thông số và kho máy cũ."));
        leftShowcase.add(Box.createVerticalStrut(16));
        leftShowcase.add(featureBullet("Bán hàng POS & Cọc mã QR", "Đặt hàng, thanh toán cọc QR và in hóa đơn."));
        leftShowcase.add(Box.createVerticalStrut(16));
        leftShowcase.add(featureBullet("Phân quyền 3 vai trò bảo mật", "Tự động mở giao diện Khách, Nhân viên, Admin."));
        leftShowcase.add(Box.createVerticalGlue());

        JLabel footerLeft = new JLabel("Desktop Edition  ·  Java 17 + MySQL (JDBC)");
        footerLeft.setForeground(new Color(120, 136, 158));
        footerLeft.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        footerLeft.setAlignmentX(Component.LEFT_ALIGNMENT);
        leftShowcase.add(footerLeft);

        // Bên phải: Form Đăng nhập / Đăng ký thoáng rộng
        JPanel rightForm = new JPanel(new BorderLayout(0, 14));
        rightForm.setOpaque(false);
        rightForm.setBorder(BorderFactory.createEmptyBorder(30, 42, 26, 42));

        JPanel formHead = new JPanel(new java.awt.GridLayout(2, 1, 0, 4));
        formHead.setOpaque(false);
        JLabel welcome = new JLabel("Chào mừng trở lại");
        welcome.setForeground(Ui.INK);
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 24));
        JLabel sub = new JLabel("Đăng nhập để vào đúng không gian làm việc hoặc mua sắm của bạn");
        sub.setForeground(Ui.MUTED);
        formHead.add(welcome);
        formHead.add(sub);
        rightForm.add(formHead, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        JTextField loginEmail = new JTextField();
        JPasswordField loginPassword = new JPasswordField();
        JButton loginBtn = Ui.primary("Đăng nhập");
        tabs.addTab("Đăng nhập", createLoginTab(loginEmail, loginPassword, loginBtn));
        tabs.addTab("Đăng ký khách hàng", createRegisterTab(tabs, loginEmail));
        rightForm.add(tabs, BorderLayout.CENTER);

        JButton guestBtn = Ui.flatButton("Tiếp tục với vai trò Khách vãng lai  →",
                new Color(244, 247, 251), Ui.INK, new Color(232, 238, 247), 10);
        guestBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        guestBtn.setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
        guestBtn.addActionListener(e -> {
            session = client.enterGuestMode();
            openWorkspace();
        });
        rightForm.add(guestBtn, BorderLayout.SOUTH);

        shell.add(leftShowcase, BorderLayout.WEST);
        shell.add(rightForm, BorderLayout.CENTER);

        tabs.addChangeListener(event -> getRootPane().setDefaultButton(tabs.getSelectedIndex() == 0 ? loginBtn : null));
        getRootPane().setDefaultButton(loginBtn);
        page.add(shell);
        return page;
    }

    private static JPanel featureBullet(String title, String desc) {
        JPanel box = new JPanel(new BorderLayout(10, 0));
        box.setOpaque(false);
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.setMaximumSize(new Dimension(320, 48));
        JLabel dot = new JLabel("●");
        dot.setForeground(Ui.ORANGE);
        dot.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        dot.setBorder(BorderFactory.createEmptyBorder(3, 0, 0, 0));
        dot.setVerticalAlignment(JLabel.TOP);

        JPanel text = new JPanel(new java.awt.GridLayout(2, 1, 0, 2));
        text.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setForeground(Color.WHITE);
        t.setFont(new Font("Segoe UI", Font.BOLD, 13));
        JLabel d = new JLabel(desc);
        d.setForeground(new Color(156, 172, 194));
        d.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        text.add(t);
        text.add(d);
        box.add(dot, BorderLayout.WEST);
        box.add(text, BorderLayout.CENTER);
        return box;
    }

    private static JComponent cameraLogoIcon(int size) {
        return new JComponent() {
            {
                Dimension d = new Dimension(size, size);
                setPreferredSize(d);
                setMinimumSize(d);
                setMaximumSize(d);
                setOpaque(false);
            }
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Ui.ORANGE);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(Color.WHITE);
                int pad = Math.max(6, getWidth() / 5);
                g.setStroke(new BasicStroke(2f));
                g.drawOval(pad, pad, getWidth() - pad * 2, getHeight() - pad * 2);
                int inner = getWidth() / 3;
                g.fillOval((getWidth() - inner) / 2, (getHeight() - inner) / 2, inner, inner);
                g.dispose();
            }
        };
    }

    private JPanel createLoginTab(JTextField email, JPasswordField password, JButton login) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 4, 8, 4));
        Ui.styleField(email);
        Ui.placeholder(email, "Nhập email (VD: nguoidung@mayanhvietnam.com)");
        Ui.styleField(password);
        Ui.placeholder(password, "Nhập mật khẩu của bạn");
        password.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        GridBagConstraints c = constraints();
        c.gridy = 0; c.insets = new Insets(4, 0, 10, 0); panel.add(labelAbove("Email", email, 40), c);
        c.gridy = 1; c.insets = new Insets(6, 0, 4, 0); panel.add(labelAbove("Mật khẩu", password, 40), c);

        JPanel forgotRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        forgotRow.setOpaque(false);
        JButton forgotBtn = new JButton("Quên mật khẩu?");
        forgotBtn.setBorderPainted(false);
        forgotBtn.setContentAreaFilled(false);
        forgotBtn.setFocusPainted(false);
        forgotBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        forgotBtn.setForeground(Ui.ORANGE);
        forgotBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        forgotBtn.addActionListener(e -> new ForgotPasswordDialog(this, client, email.getText().trim(), verifiedEmail -> {
            email.setText(verifiedEmail);
            password.setText("");
            password.requestFocusInWindow();
        }).setVisible(true));
        forgotRow.add(forgotBtn);
        c.gridy = 2; c.insets = new Insets(0, 0, 8, 0); panel.add(forgotRow, c);

        login.setPreferredSize(new Dimension(380, 44));
        c.gridy = 3; c.insets = new Insets(8, 0, 8, 0); panel.add(login, c);

        Runnable submit = () -> {
            char[] secret = password.getPassword();
            String emailValue = email.getText().trim();
            String passwordValue = new String(secret);
            java.util.Arrays.fill(secret, '\0');
            password.setText("");
            if (emailValue.isEmpty() || passwordValue.isEmpty()) {
                warn("Hãy nhập email và mật khẩu.");
                return;
            }
            login.setEnabled(false);
            login.setText("Đang xác thực...");
            execute("Đang đăng nhập", () -> client.signIn(emailValue, passwordValue), userSession -> {
                session = userSession;
                openWorkspace();
            }, error -> {
                login.setEnabled(true);
                login.setText("Đăng nhập");
                showError(error);
            });
        };
        login.addActionListener(event -> submit.run());
        password.addActionListener(event -> submit.run());
        email.addActionListener(event -> password.requestFocusInWindow());
        return panel;
    }

    private JPanel createRegisterTab(JTabbedPane tabs, JTextField loginEmail) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 4, 4, 4));
        JTextField fullName = new JTextField();
        JTextField phone = new JTextField();
        JTextField email = new JTextField();
        JPasswordField password = new JPasswordField();
        JPasswordField confirm = new JPasswordField();
        Ui.styleField(fullName); Ui.placeholder(fullName, "VD: Nguyễn Văn A");
        Ui.styleField(phone); Ui.placeholder(phone, "VD: 0901234567");
        Ui.styleField(email); Ui.placeholder(email, "name@example.com");
        Ui.styleField(password); Ui.placeholder(password, "Tối thiểu 6 ký tự");
        password.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");
        Ui.styleField(confirm); Ui.placeholder(confirm, "Nhập lại mật khẩu");
        confirm.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        GridBagConstraints c = constraints();
        c.insets = new Insets(3, 0, 5, 0);
        c.gridy = 0; panel.add(labelAbove("Họ và tên *", fullName, 36), c);
        c.gridy = 1; panel.add(labelAbove("Số điện thoại", phone, 36), c);
        c.gridy = 2; panel.add(labelAbove("Email *", email, 36), c);
        c.gridy = 3; panel.add(labelAbove("Mật khẩu *", password, 36), c);
        c.gridy = 4; panel.add(labelAbove("Nhập lại mật khẩu *", confirm, 36), c);
        JButton register = Ui.primary("Tạo tài khoản khách hàng");
        register.setPreferredSize(new Dimension(380, 42));
        c.gridy = 5; c.insets = new Insets(10, 0, 0, 0); panel.add(register, c);

        register.addActionListener(event -> {
            String nameVal = fullName.getText().trim();
            String phoneVal = phone.getText().trim();
            String emailVal = email.getText().trim();
            char[] p1 = password.getPassword();
            char[] p2 = confirm.getPassword();
            String passVal = new String(p1);
            String confirmVal = new String(p2);
            java.util.Arrays.fill(p1, '\0');
            java.util.Arrays.fill(p2, '\0');

            if (nameVal.isEmpty() || emailVal.isEmpty() || passVal.isEmpty()) {
                warn("Vui lòng nhập đầy đủ Họ tên, Email và Mật khẩu.");
                return;
            }
            if (!emailVal.contains("@") || !emailVal.contains(".")) {
                warn("Địa chỉ email không hợp lệ.");
                return;
            }
            if (passVal.length() < 6) {
                warn("Mật khẩu phải có ít nhất 6 ký tự.");
                return;
            }
            if (!passVal.equals(confirmVal)) {
                warn("Mật khẩu nhập lại không khớp.");
                return;
            }
            if (!phoneVal.isEmpty() && !phoneVal.matches("[0-9 .+()-]{8,20}")) {
                warn("Số điện thoại không hợp lệ.");
                return;
            }
            register.setEnabled(false);
            register.setText("Đang tạo tài khoản...");
            execute("Đang đăng ký tài khoản", () -> client.signUp(emailVal, passVal, nameVal, phoneVal), res -> {
                register.setEnabled(true);
                register.setText("Tạo tài khoản khách hàng");
                password.setText("");
                confirm.setText("");
                if (res.session() != null) {
                    session = res.session();
                    info("Đăng ký tài khoản thành công! Chào mừng " + session.displayName() + ".");
                    openWorkspace();
                } else {
                    info("Đăng ký thành công! Bạn có thể đăng nhập ngay bằng email và mật khẩu vừa tạo.");
                    loginEmail.setText(emailVal);
                    tabs.setSelectedIndex(0);
                }
            }, error -> {
                register.setEnabled(true);
                register.setText("Tạo tài khoản khách hàng");
                showError(error);
            });
        });
        confirm.addActionListener(event -> register.doClick());
        return panel;
    }

    private void logout() {
        if (session != null && !session.isGuest()) {
            if (JOptionPane.showConfirmDialog(this, "Đăng xuất khỏi phần mềm?", "Đăng xuất", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        }
        returnToAuth();
    }

    private void returnToAuth() {
        client.signOut();
        sessionGeneration++;
        root.removeAll();
        panels.clear();
        navButtons.clear();
        session = null;
        currentPanel = null;
        userNameLabel = null;
        userEmailLabel = null;
        compareButton = null;
        shopPanel = null;
        setTitle("Máy Ảnh Việt Nam | Phần mềm Desktop");
        root.add(createAuthView(), "auth");
        rootCards.show(root, "auth");
        root.revalidate();
        root.repaint();
    }

    // ------------------------------------------------------------------ Không gian làm việc hiện đại

    private void openWorkspace() {
        getRootPane().setDefaultButton(null);
        setTitle("Máy Ảnh Việt Nam | " + Labels.role(session.role()));
        root.removeAll();
        JPanel workspace = createWorkspace();
        root.add(workspace, "workspace");
        rootCards.show(root, "workspace");
        root.revalidate();
        root.repaint();
        String initial = session.isAdmin() ? "dashboard" : session.isStaff() ? "pos" : "home";
        show(initial);
    }

    private JPanel createWorkspace() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(Ui.PAGE);

        // Sidebar Obsidian (trái) có logo thương hiệu ở trên cùng
        JPanel nav = new JPanel();
        nav.setBackground(NAV_BG);
        nav.setPreferredSize(new Dimension(240, 100));
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(BorderFactory.createEmptyBorder(18, 14, 18, 14));

        JPanel navBrand = new JPanel(new BorderLayout(10, 0));
        navBrand.setOpaque(false);
        navBrand.setAlignmentX(Component.LEFT_ALIGNMENT);
        navBrand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        navBrand.setBorder(BorderFactory.createEmptyBorder(2, 6, 12, 4));
        navBrand.add(cameraLogoIcon(32), BorderLayout.WEST);
        JPanel brandText = new JPanel(new java.awt.GridLayout(2, 1));
        brandText.setOpaque(false);
        JLabel bTitle = new JLabel("MÁY ẢNH VN");
        bTitle.setForeground(Color.WHITE);
        bTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        JLabel bSub = new JLabel("Desktop Store");
        bSub.setForeground(NAV_SECTION);
        bSub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        brandText.add(bTitle);
        brandText.add(bSub);
        navBrand.add(brandText, BorderLayout.CENTER);
        nav.add(navBrand);

        JPanel divider = new JPanel();
        divider.setBackground(new Color(38, 49, 66));
        divider.setAlignmentX(Component.LEFT_ALIGNMENT);
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        divider.setPreferredSize(new Dimension(200, 1));
        nav.add(divider);
        nav.add(Box.createVerticalStrut(14));

        panels.clear();
        navButtons.clear();
        if (session.isAdmin()) {
            buildAdminScreens(nav);
        } else if (session.isStaff()) {
            buildStaffScreens(nav);
        } else {
            buildShopperScreens(nav);
        }
        page.add(nav, BorderLayout.WEST);

        // Phải: Thanh tiêu đề trắng tối giản + nội dung chính + thanh trạng thái
        JPanel rightArea = new JPanel(new BorderLayout());
        rightArea.setOpaque(false);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(10, 28, 10, 28)));

        Color roleColor = session.isAdmin() ? Ui.ORANGE
                : session.isStaff() ? Ui.BLUE
                : session.isCustomer() ? Ui.GREEN : new Color(92, 108, 124);
        Color roleBg = Ui.blend(roleColor, Color.WHITE, 0.88);
        JPanel leftHead = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftHead.setOpaque(false);
        leftHead.add(Ui.pill("●  " + Labels.role(session.role()).toUpperCase(), roleBg, roleColor));
        header.add(leftHead, BorderLayout.WEST);

        JPanel userBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        userBox.setOpaque(false);
        if (session.isShopper()) {
            compareButton = Ui.flatButton("", new Color(238, 244, 255), Ui.BLUE, new Color(224, 235, 255), 18);
            compareButton.setIcon(NavIcons.of(NavIcons.Kind.COMPARE, 14, Ui.BLUE));
            compareButton.setIconTextGap(7);
            compareButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
            compareButton.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
            compareButton.addActionListener(e -> openCompare());
            refreshCompareBadge();
            userBox.add(compareButton);
        }

        userBox.add(Ui.avatar(session.displayName(), roleColor));
        JPanel userInfo = new JPanel(new java.awt.GridLayout(2, 1));
        userInfo.setOpaque(false);
        userNameLabel = new JLabel(session.displayName());
        userNameLabel.setForeground(Ui.INK);
        userNameLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        userEmailLabel = new JLabel(session.isGuest() ? "Chế độ xem tự do" : session.email());
        userEmailLabel.setForeground(Ui.MUTED);
        userEmailLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        userInfo.add(userNameLabel);
        userInfo.add(userEmailLabel);
        userBox.add(userInfo);

        if (session.isGuest()) {
            JButton loginNow = Ui.primary("Đăng nhập / Đăng ký");
            loginNow.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            loginNow.addActionListener(e -> openAuth());
            userBox.add(loginNow);
        } else {
            JButton logout = new JButton("Đăng xuất");
            logout.setFocusPainted(false);
            logout.addActionListener(event -> logout());
            userBox.add(logout);
        }
        header.add(userBox, BorderLayout.EAST);
        rightArea.add(header, BorderLayout.NORTH);

        content.removeAll();
        content.setOpaque(false);
        panels.forEach((key, panel) -> content.add(panel, key));
        rightArea.add(content, BorderLayout.CENTER);

        status.setForeground(Ui.MUTED);
        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setBorder(BorderFactory.createEmptyBorder(4, 30, 10, 30));
        rightArea.add(status, BorderLayout.SOUTH);

        page.add(rightArea, BorderLayout.CENTER);
        return page;
    }

    private void buildAdminScreens(JPanel nav) {
        OrderPanel orderPanel = new OrderPanel(this);
        ProductPanel productPanel = new ProductPanel(this, true);
        panels.put("dashboard", new DashboardPanel(this,
                () -> { orderPanel.showPending(); show("orders"); },
                () -> { productPanel.showLowStock(); show("products"); }));
        panels.put("pos", new PosPanel(this));
        panels.put("orders", orderPanel);
        panels.put("customers", new CustomerPanel(this, true));
        panels.put("products", productPanel);
        panels.put("used-units", new UsedUnitsPanel(this, true));
        panels.put("categories", new CategoryPanel(this));
        panels.put("brands", new BrandPanel(this));
        panels.put("branches", new BranchPanel(this));
        panels.put("profile", new ProfilePanel(this));

        addSection(nav, "KINH DOANH");
        addNav(nav, "dashboard", "Tổng quan", NavIcons.Kind.DASHBOARD);
        addNav(nav, "pos", "Bán tại quầy", NavIcons.Kind.POS);
        addNav(nav, "orders", "Đơn hàng", NavIcons.Kind.ORDERS);
        addNav(nav, "customers", "Khách & Nhân sự", NavIcons.Kind.USERS);
        nav.add(Box.createVerticalStrut(12));
        addSection(nav, "HÀNG HÓA");
        addNav(nav, "products", "Sản phẩm", NavIcons.Kind.SHOP);
        addNav(nav, "used-units", "Kho máy cũ", NavIcons.Kind.CAMERA);
        addNav(nav, "categories", "Danh mục", NavIcons.Kind.CATEGORY);
        addNav(nav, "brands", "Thương hiệu", NavIcons.Kind.BRAND);
        nav.add(Box.createVerticalStrut(12));
        addSection(nav, "HỆ THỐNG");
        addNav(nav, "branches", "Chi nhánh", NavIcons.Kind.BRANCH);
        addNav(nav, "profile", "Tài khoản", NavIcons.Kind.PROFILE);
    }

    private void buildStaffScreens(JPanel nav) {
        panels.put("pos", new PosPanel(this));
        panels.put("orders", new OrderPanel(this));
        panels.put("products", new ProductPanel(this, false));
        panels.put("used-units", new UsedUnitsPanel(this, false));
        panels.put("customers", new CustomerPanel(this, false));
        panels.put("branches", new StoreBranchesPanel(this));
        panels.put("profile", new ProfilePanel(this));

        addSection(nav, "NGHIỆP VỤ BÁN HÀNG");
        addNav(nav, "pos", "Bán tại quầy (POS)", NavIcons.Kind.POS);
        addNav(nav, "orders", "Xử lý đơn hàng", NavIcons.Kind.ORDERS);
        nav.add(Box.createVerticalStrut(12));
        addSection(nav, "TRA CỨU KHO & KHÁCH");
        addNav(nav, "products", "Kho sản phẩm", NavIcons.Kind.SHOP);
        addNav(nav, "used-units", "Kho máy cũ", NavIcons.Kind.CAMERA);
        addNav(nav, "customers", "Khách hàng", NavIcons.Kind.USERS);
        addNav(nav, "branches", "Chi nhánh", NavIcons.Kind.BRANCH);
        nav.add(Box.createVerticalStrut(12));
        addSection(nav, "CÁ NHÂN");
        addNav(nav, "profile", "Tài khoản của tôi", NavIcons.Kind.PROFILE);
    }

    private void buildShopperScreens(JPanel nav) {
        shopPanel = new ShopPanel(this);
        panels.put("home", new HomePanel(this));
        panels.put("shop", shopPanel);
        panels.put("cart", new CartPanel(this));
        if (session.isCustomer()) panels.put("my-orders", new MyOrdersPanel(this));
        panels.put("branches", new StoreBranchesPanel(this));
        if (session.isCustomer()) panels.put("profile", new ProfilePanel(this));

        addSection(nav, "MUA SẮM");
        addNav(nav, "home", "Trang chủ", NavIcons.Kind.HOME);
        addNav(nav, "shop", "Cửa hàng", NavIcons.Kind.SHOP);
        addNav(nav, "cart", "Giỏ hàng", NavIcons.Kind.CART);
        if (session.isCustomer()) addNav(nav, "my-orders", "Đơn hàng của tôi", NavIcons.Kind.ORDERS);
        nav.add(Box.createVerticalStrut(12));
        addSection(nav, "THÔNG TIN");
        addNav(nav, "branches", "Chi nhánh", NavIcons.Kind.BRANCH);
        if (session.isCustomer()) addNav(nav, "profile", "Tài khoản của tôi", NavIcons.Kind.PROFILE);
    }

    private static void addSection(JPanel nav, String text) {
        JLabel section = new JLabel(text);
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.setForeground(NAV_SECTION);
        section.setFont(new Font("Segoe UI", Font.BOLD, 10));
        section.setBorder(BorderFactory.createEmptyBorder(0, 12, 8, 0));
        nav.add(section);
    }

    private void addNav(JPanel nav, String key, String text, NavIcons.Kind iconKind) {
        Ui.FlatButton button = (Ui.FlatButton) Ui.flatButton(text, NAV_BG, NAV_TEXT, new Color(29, 38, 52), 10);
        button.setIcon(NavIcons.of(iconKind));
        button.setIconTextGap(12);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setHorizontalAlignment(JButton.LEFT);
        button.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        button.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 12));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        button.addActionListener(event -> show(key));
        navButtons.put(key, button);
        nav.add(button);
        nav.add(Box.createVerticalStrut(3));
    }

    private void show(String key) {
        if (!panels.containsKey(key)) return;
        currentPanel = key;
        contentCards.show(content, key);
        navButtons.forEach((name, button) -> {
            boolean active = name.equals(key);
            button.setBackground(active ? NAV_ACTIVE : NAV_BG);
            button.setForeground(active ? Color.WHITE : NAV_TEXT);
            button.setFont(new Font("Segoe UI", active ? Font.BOLD : Font.PLAIN, 13));
            button.setLeftIndicator(active ? Ui.ORANGE : null);
        });
        panels.get(key).onShown();
    }

    // ------------------------------------------------------------------ AppContext

    @Override
    public DatabaseClient client() { return client; }

    @Override
    public UserSession session() { return session; }

    @Override
    public StoreState store() { return store; }

    @Override
    public <T> void runAsync(String message, Task<T> task, Success<T> success) {
        execute(message, task, success, this::showError);
    }

    private <T> void execute(String message, Task<T> task, Success<T> success, java.util.function.Consumer<Throwable> failure) {
        long generation = sessionGeneration;
        if (runningTasks == 0) {
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        }
        runningTasks++;
        status.setText(message + "...");
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.run(); }
            @Override protected void done() {
                if (--runningTasks == 0) setCursor(java.awt.Cursor.getDefaultCursor());
                if (generation != sessionGeneration) return;
                try { success.accept(get()); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); failure.accept(error); }
                catch (ExecutionException error) { failure.accept(error.getCause()); }
            }
        }.execute();
    }

    @Override
    public void setStatus(String message) { status.setText(message); }

    @Override
    public void showError(Throwable error) {
        status.setText("Không hoàn tất thao tác");
        String message = error.getMessage() == null ? error.toString() : error.getMessage();
        if (isConnectionError(error)) {
            message = "Không kết nối được tới máy chủ MySQL cục bộ. Hãy chạy start-mysql.bat rồi thử lại.\n(" + message + ")";
        }
        JOptionPane.showMessageDialog(this, message, "Có lỗi", JOptionPane.ERROR_MESSAGE);
    }

    private static boolean isConnectionError(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof java.net.ConnectException || t instanceof java.sql.SQLNonTransientConnectionException) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void warn(String message) {
        JOptionPane.showMessageDialog(this, message, "Thông tin", JOptionPane.WARNING_MESSAGE);
    }

    @Override
    public void info(String message) {
        JOptionPane.showMessageDialog(this, message, "Thành công", JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void navigate(String screenKey) { show(screenKey); }

    @Override
    public void browseShop(String productType, boolean usedOnly) {
        if (shopPanel != null) shopPanel.applyPresetFilter(productType, usedOnly);
        show("shop");
    }

    @Override
    public void openCompare() {
        new CompareDialog(this, this).setVisible(true);
        refreshCompareBadge();
        if (currentPanel != null && panels.containsKey(currentPanel)) {
            panels.get(currentPanel).onShown();
        }
    }

    @Override
    public void refreshCompareBadge() {
        if (compareButton != null) {
            compareButton.setText("So sánh (" + store.compareCount() + "/" + StoreState.MAX_COMPARE + ")");
        }
    }

    @Override
    public void openAuth() { returnToAuth(); }

    @Override
    public void updateSession(UserSession updated) {
        session = updated;
        if (userNameLabel != null) userNameLabel.setText(session.displayName());
        if (userEmailLabel != null) userEmailLabel.setText(session.isGuest() ? "Chế độ xem tự do" : session.email());
    }

    @Override
    public void dataChanged() {
        panels.forEach((key, panel) -> { if (!key.equals(currentPanel)) panel.markStale(); });
    }

    // ------------------------------------------------------------------ Tiện ích bố cục

    private static JPanel labelAbove(String label, Component field, int height) {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setOpaque(false);
        JLabel text = new JLabel(label);
        text.setForeground(Ui.INK);
        text.setFont(new Font("Segoe UI", Font.BOLD, 12));
        panel.add(text, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        field.setPreferredSize(new Dimension(380, height));
        return panel;
    }

    private static GridBagConstraints constraints() {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; c.anchor = GridBagConstraints.CENTER;
        return c;
    }
}
