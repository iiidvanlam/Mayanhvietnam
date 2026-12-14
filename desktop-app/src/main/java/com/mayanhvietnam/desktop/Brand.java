package com.mayanhvietnam.desktop;

/** Thương hiệu / hãng sản xuất (bảng MySQL brands). */
public final class Brand {
    public long id;
    public String name = "";
    public String slug = "";
    public String country = "";
    public int sortOrder;
    public boolean isActive = true;

    public Brand() {}

    public Brand(long id, String name) {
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
