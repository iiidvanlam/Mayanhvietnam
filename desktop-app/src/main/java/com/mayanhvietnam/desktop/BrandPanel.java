package com.mayanhvietnam.desktop;

import java.util.List;

/** Quản lý thương hiệu / hãng sản xuất. */
final class BrandPanel extends CrudPanel<Brand> {
    BrandPanel(AppContext ctx) {
        super(ctx, "Thương hiệu", "Các hãng máy ảnh, ống kính và phụ kiện cửa hàng phân phối", "thương hiệu", List.of(
                new Ui.Column<Brand>("Tên thương hiệu", String.class, b -> b.name),
                new Ui.Column<Brand>("Slug", String.class, b -> b.slug),
                new Ui.Column<Brand>("Quốc gia", String.class, b -> b.country),
                new Ui.Column<Brand>("Thứ tự", Integer.class, b -> b.sortOrder),
                new Ui.Column<Brand>("Trạng thái", String.class, b -> b.isActive ? "Hiển thị" : "Đã ẩn")), true);
        Ui.setWidths(table, 260, 220, 160, 70, 90);
    }

    @Override
    protected List<Brand> load() throws Exception { return ctx.client().loadBrands(); }

    @Override
    protected void save(Brand item) throws Exception { ctx.client().saveBrand(item); }

    @Override
    protected void delete(Brand item) throws Exception { ctx.client().deleteBrand(item.id); }

    @Override
    protected String displayName(Brand item) { return item.name; }

    @Override
    protected Brand openEditor(Brand existing) {
        Brand b = existing == null ? new Brand() : existing;
        FormDialog form = new FormDialog(this, existing == null ? "Thêm thương hiệu" : "Sửa thương hiệu")
                .text("name", "Tên thương hiệu", b.name)
                .text("slug", "Slug (để trống = tự tạo)", b.slug)
                .text("country", "Quốc gia", b.country)
                .number("sort", "Thứ tự hiển thị", b.sortOrder)
                .check("active", "Hiển thị trong cửa hàng", b.isActive)
                .rules(f -> {
                    if (f.text("name").isEmpty()) return "Hãy nhập tên thương hiệu.";
                    if (!f.isNumber("sort")) return "Thứ tự hiển thị phải là số nguyên không âm.";
                    return null;
                });
        if (!form.open()) return null;
        Brand result = new Brand();
        result.id = b.id;
        result.name = form.text("name");
        result.slug = form.text("slug").isEmpty() ? Ui.slugify(result.name) : Ui.slugify(form.text("slug"));
        result.country = form.text("country");
        result.sortOrder = (int) form.number("sort");
        result.isActive = form.checked("active");
        return result;
    }
}
