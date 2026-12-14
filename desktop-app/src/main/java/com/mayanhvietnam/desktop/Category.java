package com.mayanhvietnam.desktop;

/** Danh mục sản phẩm (bảng MySQL categories). */
public final class Category {
    public long id;
    public Long parentId;
    public String name = "";
    public String slug = "";
    public String description = "";
    public int sortOrder;
    public boolean isActive = true;
    /** Tên danh mục cha, chỉ dùng để hiển thị (không lưu vào database). */
    public transient String parentName = "";

    public Category() {}

    public Category(long id, String name) {
        this.id = id;
        this.name = name;
    }

    public long id() { return id; }
    public String name() { return name; }

    @Override
    public String toString() {
        return name;
    }
}
