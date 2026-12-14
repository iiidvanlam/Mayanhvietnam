package com.mayanhvietnam.desktop;

/** Máy ảnh / ống kính đã qua sử dụng (bảng MySQL used_units). */
public final class UsedUnit {
    public long id;
    public long productId;
    public long branchId;
    public String conditionGrade = "";
    public String serialNumber = "";
    public String shutterCount = "";
    public long price;
    public int warrantyMonths;
    public int testDays;
    public String includedAccessories = "";
    public String notes = "";
    public boolean isAvailable = true;
    public Branch branch;
    public Product product;

    public String branchName() { return branch == null ? "" : branch.name; }
    public String productName() { return product == null ? "" : product.name; }
}
