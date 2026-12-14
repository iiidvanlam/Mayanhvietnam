package com.mayanhvietnam.desktop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Quản lý danh mục sản phẩm (hỗ trợ danh mục cha - con). */
final class CategoryPanel extends CrudPanel<Category> {
    private static final Category NO_PARENT = new Category(0, "(Không có - danh mục gốc)");

    CategoryPanel(AppContext ctx) {
        super(ctx, "Danh mục sản phẩm", "Nhóm hàng hiển thị trong cửa hàng, hỗ trợ danh mục cha - con", "danh mục", List.of(
                new Ui.Column<Category>("Tên danh mục", String.class, c -> c.name),
                new Ui.Column<Category>("Slug", String.class, c -> c.slug),
                new Ui.Column<Category>("Danh mục cha", String.class, c -> c.parentName),
                new Ui.Column<Category>("Thứ tự", Integer.class, c -> c.sortOrder),
                new Ui.Column<Category>("Trạng thái", String.class, c -> c.isActive ? "Hiển thị" : "Đã ẩn")), true);
        Ui.setWidths(table, 260, 220, 220, 70, 90);
    }

    @Override
    protected List<Category> load() throws Exception {
        List<Category> rows = ctx.client().loadCategories();
        Map<Long, String> names = new HashMap<>();
        for (Category c : rows) names.put(c.id, c.name);
        for (Category c : rows) c.parentName = c.parentId == null ? "" : names.getOrDefault(c.parentId, "");
        return rows;
    }

    @Override
    protected void save(Category item) throws Exception { ctx.client().saveCategory(item); }

    @Override
    protected void delete(Category item) throws Exception { ctx.client().deleteCategory(item.id); }

    @Override
    protected String displayName(Category item) { return item.name; }

    @Override
    protected Category openEditor(Category existing) {
        Category c = existing == null ? new Category() : existing;
        List<Category> parents = new ArrayList<>();
        parents.add(NO_PARENT);
        Category selectedParent = NO_PARENT;
        for (Category other : model.rows()) {
            if (other.id == c.id) continue;
            parents.add(other);
            if (c.parentId != null && other.id == c.parentId) selectedParent = other;
        }
        FormDialog form = new FormDialog(this, existing == null ? "Thêm danh mục" : "Sửa danh mục")
                .text("name", "Tên danh mục", c.name)
                .text("slug", "Slug (để trống = tự tạo)", c.slug)
                .combo("parent", "Danh mục cha", selectedParent, parents.toArray(Category[]::new))
                .area("description", "Mô tả", c.description)
                .number("sort", "Thứ tự hiển thị", c.sortOrder)
                .check("active", "Hiển thị trong cửa hàng", c.isActive)
                .rules(f -> {
                    if (f.text("name").isEmpty()) return "Hãy nhập tên danh mục.";
                    if (!f.isNumber("sort")) return "Thứ tự hiển thị phải là số nguyên không âm.";
                    return null;
                });
        if (!form.open()) return null;
        Category result = new Category();
        result.id = c.id;
        result.name = form.text("name");
        result.slug = form.text("slug").isEmpty() ? Ui.slugify(result.name) : Ui.slugify(form.text("slug"));
        Category parent = (Category) form.selected("parent");
        result.parentId = parent == null || parent.id == 0 ? null : parent.id;
        result.description = form.text("description");
        result.sortOrder = (int) form.number("sort");
        result.isActive = form.checked("active");
        return result;
    }
}
