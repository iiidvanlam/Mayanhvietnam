package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Hộp thoại thêm / sửa sản phẩm đầy đủ cho Quản trị viên trên ứng dụng Desktop Java Swing:
 * lưu ảnh từ máy tính vào thư mục cục bộ, giá kép chính hãng/nhập khẩu, Flash Sale,
 * mô tả, thông số kỹ thuật, trong hộp, quà tặng, video review và quản lý biến thể (product_variants).
 */
final class ProductDialog extends JDialog {
    private record SubTypeItem(String code, String label) {
        @Override public String toString() { return label; }
    }

    private final AppContext ctx;
    private final Product product;
    private final JTextField sku = new JTextField(24);
    private final JTextField name = new JTextField(24);
    private final JTextField officialPrice = new JTextField(24);
    private final JTextField originalPrice = new JTextField(24);
    private final JTextField importPrice = new JTextField(24);
    private final JTextField cashDiscount = new JTextField(24);
    private final JTextField stock = new JTextField(24);
    private final JTextField warranty = new JTextField(24);
    private final JTextField promoBadge = new JTextField(24);
    private final JTextField thumbnailUrl = new JTextField(24);
    private final JTextField videoUrl = new JTextField(24);
    private final ImageStore.ImageBox preview = new ImageStore.ImageBox(130, 102);
    private final JComboBox<ProductType> productType = new JComboBox<>(ProductType.values());
    private final JComboBox<SubTypeItem> subType = new JComboBox<>();
    private final JCheckBox active = new JCheckBox("Đang kinh doanh");
    private final JCheckBox featured = new JCheckBox("Nổi bật (Banner)");
    private final JCheckBox flashSale = new JCheckBox("Flash Sale");
    private final JComboBox<Category> category;
    private final JComboBox<Brand> brand;

    private final JTextArea description = new JTextArea(4, 34);
    private final JTextArea galleryUrls = new JTextArea(3, 34);
    private final JTextArea promoGifts = new JTextArea(3, 34);
    private final JTextArea highlightSpecs = new JTextArea(3, 34);
    private final JTextArea inTheBox = new JTextArea(3, 34);
    private final JTextArea specsText = new JTextArea(6, 34);

    private final Ui.ListTableModel<ProductVariant> variantModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<ProductVariant>("Tên phiên bản / Kit", String.class, v -> v.label),
            new Ui.Column<ProductVariant>("Màu (Hex)", String.class, v -> v.colorHex),
            new Ui.Column<ProductVariant>("Giá riêng (0 = theo giá SP)", Ui.Money.class, v -> new Ui.Money(v.priceOverride)),
            new Ui.Column<ProductVariant>("Tồn kho", Integer.class, v -> v.stockQuantity)));
    private final JTable variantTable = new JTable(variantModel);

    private boolean saved;

    ProductDialog(Component owner, AppContext ctx, Product existing, List<Category> categories, List<Brand> brands) {
        super(javax.swing.SwingUtilities.getWindowAncestor(owner), existing == null ? "Thêm sản phẩm" : "Sửa sản phẩm", ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        this.product = existing == null ? new Product() : copy(existing);
        this.category = new JComboBox<>(categories.toArray(Category[]::new));
        this.brand = new JComboBox<>(brands.toArray(Brand[]::new));

        subType.addItem(new SubTypeItem("", "(Không chọn)"));
        for (Map.Entry<String, String> e : Labels.SUB_TYPES.entrySet()) {
            subType.addItem(new SubTypeItem(e.getKey(), e.getValue()));
        }

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(820, 700);
        setMinimumSize(new Dimension(760, 620));
        setLocationRelativeTo(owner);
        buildUi();
        if (existing != null) {
            fill(existing);
            loadVariants();
        } else {
            originalPrice.setText("0");
            importPrice.setText("0");
            cashDiscount.setText("0");
            stock.setText("0");
            warranty.setText("12");
            active.setSelected(true);
        }
    }

    boolean isSaved() { return saved; }

    Product getProduct() { return product; }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));

        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setOpaque(false);
        JLabel heading = new JLabel(product.id == 0 ? "Thêm sản phẩm mới" : "Cập nhật sản phẩm #" + product.id);
        heading.setFont(heading.getFont().deriveFont(java.awt.Font.BOLD, 19f));
        header.add(heading, BorderLayout.CENTER);
        header.add(preview, BorderLayout.EAST);
        content.add(header, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        JScrollPane basicScroll = new JScrollPane(buildBasicTab(),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        basicScroll.getVerticalScrollBar().setUnitIncrement(16);
        JScrollPane specsScroll = new JScrollPane(buildSpecsTab(),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        specsScroll.getVerticalScrollBar().setUnitIncrement(16);
        tabs.addTab("1. Thông tin & Giá", basicScroll);
        tabs.addTab("2. Mô tả, Thông số & Ảnh", specsScroll);
        tabs.addTab("3. Biến thể (Màu / Kit)", buildVariantsTab());
        content.add(tabs, BorderLayout.CENTER);

        JButton cancel = new JButton("Hủy");
        cancel.addActionListener(event -> dispose());
        JButton save = Ui.primary("Lưu sản phẩm");
        save.addActionListener(event -> save());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.add(cancel);
        buttons.add(save);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(save);
    }

    private JPanel buildBasicTab() {
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        int row = 0;
        addRow(fields, row++, "Mã SKU *", sku);
        addRow(fields, row++, "Tên sản phẩm *", name);
        addRow(fields, row++, "Danh mục *", category);
        addRow(fields, row++, "Thương hiệu *", brand);
        addRow(fields, row++, "Loại sản phẩm", productType);
        addRow(fields, row++, "Dòng chi tiết (sub-type)", subType);
        addRow(fields, row++, "Giá chính hãng (VNĐ) *", officialPrice);
        addRow(fields, row++, "Giá gốc gạch ngang (VNĐ)", originalPrice);
        addRow(fields, row++, "Giá nhập khẩu (VNĐ, 0=không có)", importPrice);
        addRow(fields, row++, "Giảm tiền mặt (VNĐ)", cashDiscount);
        addRow(fields, row++, "Tồn kho mới", stock);
        addRow(fields, row++, "Bảo hành (tháng)", warranty);
        addRow(fields, row++, "Nhãn khuyến mãi (HOT/QUÀ)", promoBadge);

        JPanel thumbPanel = new JPanel(new BorderLayout(6, 0));
        thumbPanel.setOpaque(false);
        thumbnailUrl.setColumns(16);
        JButton uploadMain = Ui.primary("Chọn ảnh từ máy");
        uploadMain.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        uploadMain.addActionListener(e -> pickAndUploadImage(url -> {
            thumbnailUrl.setText(url);
            preview.setUrl(url);
        }));
        thumbPanel.add(thumbnailUrl, BorderLayout.CENTER);
        thumbPanel.add(uploadMain, BorderLayout.EAST);
        addRow(fields, row++, "Ảnh đại diện", thumbPanel);

        JPanel flags = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        flags.setOpaque(false);
        flags.add(active);
        flags.add(featured);
        flags.add(flashSale);
        addRow(fields, row, "Hiển thị", flags);

        thumbnailUrl.addActionListener(e -> preview.setUrl(thumbnailUrl.getText().trim()));
        thumbnailUrl.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) { preview.setUrl(thumbnailUrl.getText().trim()); }
        });
        return fields;
    }

    private JPanel buildSpecsTab() {
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        for (JTextArea a : List.of(description, galleryUrls, promoGifts, highlightSpecs, inTheBox, specsText)) {
            a.setLineWrap(true);
            a.setWrapStyleWord(true);
        }
        int row = 0;
        addRow(fields, row++, "Link Video Review (YouTube)", videoUrl);

        JPanel galleryPanel = new JPanel(new BorderLayout(0, 6));
        galleryPanel.setOpaque(false);
        JButton uploadGallery = new JButton("+ Thêm ảnh từ máy vào gallery");
        uploadGallery.setFocusPainted(false);
        uploadGallery.addActionListener(e -> pickAndUploadImage(url -> {
            String cur = galleryUrls.getText().trim();
            galleryUrls.setText(cur.isEmpty() ? url : cur + "\n" + url);
        }));
        galleryPanel.add(new JScrollPane(galleryUrls), BorderLayout.CENTER);
        galleryPanel.add(uploadGallery, BorderLayout.SOUTH);
        addRow(fields, row++, "Ảnh gallery (mỗi dòng 1 link)", galleryPanel);

        addRow(fields, row++, "Mô tả sản phẩm", new JScrollPane(description));
        addRow(fields, row++, "Quà tặng kèm (mỗi dòng 1 mục)", new JScrollPane(promoGifts));
        addRow(fields, row++, "Điểm nổi bật (mỗi dòng 1 mục)", new JScrollPane(highlightSpecs));
        addRow(fields, row++, "Trong hộp gồm (mỗi dòng 1 mục)", new JScrollPane(inTheBox));
        addRow(fields, row, "Thông số kỹ thuật\n(Định dạng Tên: Giá trị)", new JScrollPane(specsText));
        return fields;
    }

    private JPanel buildVariantsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        if (product.id == 0) {
            JLabel hint = new JLabel("Hãy lưu sản phẩm mới trước, sau đó bấm Sửa để thêm các biến thể (Màu sắc / Combo Kit).");
            hint.setForeground(Ui.MUTED);
            panel.add(hint, BorderLayout.NORTH);
            return panel;
        }
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton addVar = Ui.primary("+ Thêm biến thể");
        JButton delVar = new JButton("Xóa biến thể");
        delVar.setFocusPainted(false);
        bar.add(addVar);
        bar.add(delVar);
        panel.add(bar, BorderLayout.NORTH);

        Ui.styleTable(variantTable);
        panel.add(new JScrollPane(variantTable), BorderLayout.CENTER);

        addVar.addActionListener(e -> addVariant());
        delVar.addActionListener(e -> deleteVariant());
        return panel;
    }

    private void loadVariants() {
        if (product.id <= 0) return;
        ctx.runAsync("Đang tải biến thể", () -> ctx.client().loadProductVariants(product.id), variantModel::setRows);
    }

    private void addVariant() {
        FormDialog form = new FormDialog(this, "Thêm biến thể sản phẩm")
                .text("label", "Tên phiên bản (VD: Body Only / Kit 28-70mm)", "")
                .text("color", "Mã màu Hex (VD: #151414)", "#151414")
                .number("price", "Giá riêng (VNĐ, 0 = dùng giá SP)", 0)
                .number("stock", "Tồn kho phiên bản", 5)
                .rules(f -> {
                    if (f.text("label").isEmpty()) return "Hãy nhập tên phiên bản.";
                    if (!f.isNumber("price") || !f.isNumber("stock")) return "Giá và tồn kho phải là số không âm.";
                    return null;
                });
        if (!form.open()) return;
        ProductVariant v = new ProductVariant();
        v.productId = product.id;
        v.label = form.text("label");
        v.colorHex = form.text("color").isEmpty() ? "#151414" : form.text("color");
        v.priceOverride = form.number("price");
        v.stockQuantity = (int) form.number("stock");
        v.sortOrder = variantModel.getRowCount();
        ctx.runAsync("Đang thêm biến thể", () -> { ctx.client().saveProductVariant(v); return null; }, ignored -> loadVariants());
    }

    private void deleteVariant() {
        int row = variantTable.getSelectedRow();
        if (row < 0) { showValidation("Chọn biến thể cần xóa trước."); return; }
        ProductVariant v = variantModel.get(variantTable.convertRowIndexToModel(row));
        if (JOptionPane.showConfirmDialog(this, "Xóa biến thể \"" + v.label + "\"?", "Xác nhận", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        ctx.runAsync("Đang xóa biến thể", () -> { ctx.client().deleteProductVariant(v.id); return null; }, ignored -> loadVariants());
    }

    private void pickAndUploadImage(java.util.function.Consumer<String> onUploaded) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Chọn ảnh sản phẩm từ máy tính");
        chooser.setFileFilter(new FileNameExtensionFilter("Hình ảnh (*.jpg, *.jpeg, *.png, *.webp)", "jpg", "jpeg", "png", "webp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        ctx.runAsync("Đang lưu ảnh sản phẩm", () -> ctx.client().uploadProductImage(file.toPath()), url -> {
            onUploaded.accept(url);
            ctx.info("Đã lưu ảnh vào thư mục cục bộ: " + url);
        });
    }

    private static void addRow(JPanel panel, int row, String label, Component field) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0; left.gridy = row; left.anchor = GridBagConstraints.FIRST_LINE_START;
        left.insets = new Insets(8, 0, 6, 14);
        panel.add(new JLabel("<html>" + label.replace("\n", "<br/>") + "</html>"), left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1; right.gridy = row; right.weightx = 1; right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(6, 0, 6, 0);
        panel.add(field, right);
    }

    private void fill(Product existing) {
        sku.setText(existing.sku);
        name.setText(existing.name);
        officialPrice.setText(Long.toString(existing.officialPrice));
        originalPrice.setText(Long.toString(existing.originalPrice));
        importPrice.setText(Long.toString(existing.importPrice));
        cashDiscount.setText(Long.toString(existing.cashDiscount));
        stock.setText(Integer.toString(existing.stockQuantity));
        warranty.setText(Integer.toString(existing.warrantyMonths));
        promoBadge.setText(existing.promoBadge == null ? "" : existing.promoBadge);
        thumbnailUrl.setText(existing.thumbnailUrl == null ? "" : existing.thumbnailUrl);
        videoUrl.setText(existing.videoReviewUrl == null ? "" : existing.videoReviewUrl);
        preview.setUrl(existing.thumbnailUrl);
        for (int i = 0; i < productType.getItemCount(); i++) {
            if (productType.getItemAt(i).value().equals(existing.productType)) productType.setSelectedIndex(i);
        }
        for (int i = 0; i < subType.getItemCount(); i++) {
            if (subType.getItemAt(i).code().equalsIgnoreCase(existing.subType == null ? "" : existing.subType)) subType.setSelectedIndex(i);
        }
        active.setSelected(existing.active);
        featured.setSelected(existing.featured);
        flashSale.setSelected(existing.flashSale);
        selectCategory(existing.categoryId);
        selectBrand(existing.brandId);

        description.setText(existing.description == null ? "" : existing.description);
        galleryUrls.setText(joinLines(existing.galleryUrls));
        promoGifts.setText(joinLines(existing.promoGifts));
        highlightSpecs.setText(joinLines(existing.highlightSpecs));
        inTheBox.setText(joinLines(existing.inTheBox));
        StringBuilder sp = new StringBuilder();
        if (existing.specsJson != null) {
            existing.specsJson.forEach((k, v) -> sp.append(k).append(": ").append(v).append('\n'));
        }
        specsText.setText(sp.toString().trim());
    }

    private void selectCategory(long id) {
        for (int i = 0; i < category.getItemCount(); i++) if (category.getItemAt(i).id() == id) category.setSelectedIndex(i);
    }

    private void selectBrand(long id) {
        for (int i = 0; i < brand.getItemCount(); i++) if (brand.getItemAt(i).id() == id) brand.setSelectedIndex(i);
    }

    private void save() {
        String cleanSku = sku.getText().trim();
        String cleanName = name.getText().trim();
        if (cleanSku.isEmpty() || cleanName.isEmpty() || category.getSelectedItem() == null || brand.getSelectedItem() == null) {
            showValidation("Hãy nhập SKU, tên sản phẩm, danh mục và thương hiệu.");
            return;
        }
        try {
            long price = parseNonNegativeLong(officialPrice.getText(), "Giá chính hãng");
            long oldPrice = parseNonNegativeLong(originalPrice.getText(), "Giá gốc");
            long impPrice = parseNonNegativeLong(importPrice.getText(), "Giá nhập khẩu");
            long discount = parseNonNegativeLong(cashDiscount.getText(), "Giảm tiền mặt");
            int quantity = Math.toIntExact(parseNonNegativeLong(stock.getText(), "Tồn kho"));
            int warrantyMonths = Math.toIntExact(parseNonNegativeLong(warranty.getText(), "Bảo hành"));
            if (active.isSelected() && price <= 0) {
                showValidation("Sản phẩm đang mở bán phải có Giá chính hãng lớn hơn 0.");
                return;
            }
            if (price > 0 && discount >= price) {
                showValidation("Số tiền giảm giá tiền mặt phải nhỏ hơn Giá chính hãng.");
                return;
            }
            product.sku = cleanSku;
            product.name = cleanName;
            product.slug = product.id == 0 || product.slug.isBlank() ? Ui.slugify(cleanName) : product.slug;
            product.categoryId = ((Category) category.getSelectedItem()).id();
            product.brandId = ((Brand) brand.getSelectedItem()).id();
            product.productType = ((ProductType) productType.getSelectedItem()).value();
            product.subType = ((SubTypeItem) subType.getSelectedItem()).code();
            product.officialPrice = price;
            product.originalPrice = oldPrice;
            product.importPrice = impPrice;
            product.cashDiscount = discount;
            product.stockQuantity = quantity;
            product.warrantyMonths = warrantyMonths;
            product.promoBadge = promoBadge.getText().trim();
            product.thumbnailUrl = thumbnailUrl.getText().trim();
            product.videoReviewUrl = videoUrl.getText().trim();
            product.description = description.getText().trim();
            product.galleryUrls = splitLines(galleryUrls.getText());
            if (!product.thumbnailUrl.isBlank() && !product.galleryUrls.contains(product.thumbnailUrl)) {
                product.galleryUrls.add(0, product.thumbnailUrl);
            }
            product.promoGifts = splitLines(promoGifts.getText());
            product.highlightSpecs = splitLines(highlightSpecs.getText());
            product.inTheBox = splitLines(inTheBox.getText());
            product.specsJson = parseSpecs(specsText.getText());
            product.active = active.isSelected();
            product.featured = featured.isSelected();
            product.flashSale = flashSale.isSelected();
            saved = true;
            dispose();
        } catch (NumberFormatException | ArithmeticException error) {
            showValidation("Giá, giảm giá, tồn kho và bảo hành phải là số nguyên không âm.");
        }
    }

    private static String joinLines(List<String> lines) {
        return lines == null || lines.isEmpty() ? "" : String.join("\n", lines);
    }

    private static List<String> splitLines(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out;
    }

    private static Map<String, String> parseSpecs(String text) {
        Map<String, String> map = new LinkedHashMap<>();
        if (text == null) return map;
        for (String line : text.split("\\R")) {
            int sep = line.indexOf(':');
            if (sep > 0) {
                String k = line.substring(0, sep).trim();
                String v = line.substring(sep + 1).trim();
                if (!k.isEmpty() && !v.isEmpty()) map.put(k, v);
            }
        }
        return map;
    }

    private static long parseNonNegativeLong(String text, String label) {
        String clean = text.trim().replace(".", "").replace(",", "").replace(" ", "");
        if (clean.isEmpty()) return 0;
        long value = Long.parseLong(clean);
        if (value < 0) throw new NumberFormatException(label + " phải không âm");
        return value;
    }

    private void showValidation(String message) {
        JOptionPane.showMessageDialog(this, message, "Kiểm tra dữ liệu", JOptionPane.WARNING_MESSAGE);
    }

    private static Product copy(Product source) {
        Product target = new Product();
        target.id = source.id;
        target.sku = source.sku;
        target.name = source.name;
        target.slug = source.slug;
        target.categoryId = source.categoryId;
        target.brandId = source.brandId;
        target.productType = source.productType;
        target.subType = source.subType;
        target.officialPrice = source.officialPrice;
        target.originalPrice = source.originalPrice;
        target.importPrice = source.importPrice;
        target.cashDiscount = source.cashDiscount;
        target.stockQuantity = source.stockQuantity;
        target.warrantyMonths = source.warrantyMonths;
        target.featured = source.featured;
        target.flashSale = source.flashSale;
        target.promoBadge = source.promoBadge;
        target.description = source.description;
        target.thumbnailUrl = source.thumbnailUrl;
        target.videoReviewUrl = source.videoReviewUrl;
        target.galleryUrls = source.galleryUrls == null ? new ArrayList<>() : new ArrayList<>(source.galleryUrls);
        target.promoGifts = source.promoGifts == null ? new ArrayList<>() : new ArrayList<>(source.promoGifts);
        target.highlightSpecs = source.highlightSpecs == null ? new ArrayList<>() : new ArrayList<>(source.highlightSpecs);
        target.inTheBox = source.inTheBox == null ? new ArrayList<>() : new ArrayList<>(source.inTheBox);
        target.specsJson = source.specsJson == null ? new LinkedHashMap<>() : new LinkedHashMap<>(source.specsJson);
        target.active = source.active;
        return target;
    }
}
