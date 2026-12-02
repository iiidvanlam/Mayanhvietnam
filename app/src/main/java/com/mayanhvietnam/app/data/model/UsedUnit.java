package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class UsedUnit implements Serializable {
    @SerializedName("id")
    private Long id;

    @SerializedName("product_id")
    private long productId;

    @SerializedName("branch_id")
    private long branchId;

    @SerializedName("condition_grade")
    private String conditionGrade;

    @SerializedName("serial_number")
    private String serialNumber;

    @SerializedName("shutter_count")
    private String shutterCount;

    @SerializedName("price")
    private long price;

    @SerializedName("warranty_months")
    private int warrantyMonths = 6;

    @SerializedName("test_days")
    private int testDays = 15;

    @SerializedName("included_accessories")
    private String includedAccessories;

    @SerializedName("notes")
    private String notes;

    @SerializedName("is_available")
    private boolean isAvailable = true;

    @SerializedName("branches")
    private Branch branch;

    public UsedUnit() {}

    public long getId() { return id != null ? id : 0L; }
    public void setId(Long id) { this.id = id; }

    public long getProductId() { return productId; }
    public void setProductId(long productId) { this.productId = productId; }

    public long getBranchId() { return branchId; }
    public void setBranchId(long branchId) { this.branchId = branchId; }

    public String getConditionGrade() { return conditionGrade != null ? conditionGrade : "Like new"; }
    public void setConditionGrade(String conditionGrade) { this.conditionGrade = conditionGrade; }

    public String getSerialNumber() { return serialNumber != null ? serialNumber : ""; }
    public void setSerialNumber(String serialNumber) { this.serialNumber = serialNumber; }

    public String getShutterCount() { return shutterCount != null ? shutterCount : ""; }
    public void setShutterCount(String shutterCount) { this.shutterCount = shutterCount; }

    public long getPrice() { return price; }
    public void setPrice(long price) { this.price = price; }

    public int getWarrantyMonths() { return warrantyMonths; }
    public void setWarrantyMonths(int warrantyMonths) { this.warrantyMonths = warrantyMonths; }

    public int getTestDays() { return testDays; }
    public void setTestDays(int testDays) { this.testDays = testDays; }

    public String getIncludedAccessories() {
        return includedAccessories != null ? includedAccessories : "Pin zin, sạc zin, dây đeo";
    }
    public void setIncludedAccessories(String includedAccessories) {
        this.includedAccessories = includedAccessories;
    }

    public String getNotes() { return notes != null ? notes : ""; }
    public void setNotes(String notes) { this.notes = notes; }

    public boolean isAvailable() { return isAvailable; }
    public void setAvailable(boolean available) { isAvailable = available; }

    public Branch getBranch() { return branch; }
    public void setBranch(Branch branch) { this.branch = branch; }

    public String getBranchName() {
        return branch != null ? branch.getName() : ("Chi nhánh #" + branchId);
    }
}
