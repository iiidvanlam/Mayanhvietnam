package com.mayanhvietnam.desktop;

import java.util.List;

/** Quản lý hệ thống chi nhánh cửa hàng. */
final class BranchPanel extends CrudPanel<Branch> {
    BranchPanel(AppContext ctx) {
        super(ctx, "Chi nhánh", "Địa chỉ, số điện thoại và giờ mở cửa của các cửa hàng", "chi nhánh", List.of(
                new Ui.Column<Branch>("Tên chi nhánh", String.class, b -> b.name),
                new Ui.Column<Branch>("Thành phố", String.class, b -> b.city),
                new Ui.Column<Branch>("Địa chỉ", String.class, b -> b.address),
                new Ui.Column<Branch>("Điện thoại", String.class, b -> b.phone),
                new Ui.Column<Branch>("Giờ mở cửa", String.class, b -> b.openingHours),
                new Ui.Column<Branch>("Trạng thái", String.class, b -> b.isActive ? "Hoạt động" : "Tạm đóng")), true);
        Ui.setWidths(table, 200, 110, 320, 110, 220, 90);
    }

    @Override
    protected List<Branch> load() throws Exception { return ctx.client().loadBranches(); }

    @Override
    protected void save(Branch item) throws Exception { ctx.client().saveBranch(item); }

    @Override
    protected void delete(Branch item) throws Exception { ctx.client().deleteBranch(item.id); }

    @Override
    protected String displayName(Branch item) { return item.name; }

    @Override
    protected Branch openEditor(Branch existing) {
        Branch b = existing == null ? new Branch() : existing;
        FormDialog form = new FormDialog(this, existing == null ? "Thêm chi nhánh" : "Sửa chi nhánh")
                .text("name", "Tên chi nhánh", b.name)
                .text("city", "Thành phố", b.city)
                .area("address", "Địa chỉ", b.address)
                .text("phone", "Điện thoại", b.phone)
                .text("zalo", "Zalo", b.zaloPhone)
                .text("hours", "Giờ mở cửa", b.openingHours)
                .text("maps", "Link Google Maps", b.mapsUrl)
                .number("sort", "Thứ tự hiển thị", b.sortOrder)
                .check("active", "Đang hoạt động", b.isActive)
                .rules(f -> {
                    if (f.text("name").isEmpty() || f.text("city").isEmpty() || f.text("address").isEmpty() || f.text("phone").isEmpty()) {
                        return "Hãy nhập tên, thành phố, địa chỉ và số điện thoại.";
                    }
                    if (!f.text("phone").matches("[0-9 .+()-]{8,20}")) return "Số điện thoại không hợp lệ.";
                    if (!f.isNumber("sort")) return "Thứ tự hiển thị phải là số nguyên không âm.";
                    return null;
                });
        if (!form.open()) return null;
        Branch result = new Branch();
        result.id = b.id;
        result.name = form.text("name");
        result.city = form.text("city");
        result.address = form.text("address");
        result.phone = form.text("phone");
        result.zaloPhone = form.text("zalo");
        result.openingHours = form.text("hours");
        result.mapsUrl = form.text("maps");
        result.sortOrder = (int) form.number("sort");
        result.isActive = form.checked("active");
        return result;
    }
}
