package com.mayanhvietnam.desktop;

public record ProductType(String value, String label) {
    private static final ProductType[] VALUES = {
            new ProductType("camera", "Máy ảnh"),
            new ProductType("lens", "Ống kính"),
            new ProductType("video_camera", "Máy quay video"),
            new ProductType("action_camera", "Action camera"),
            new ProductType("flycam", "Flycam"),
            new ProductType("studio", "Thiết bị studio"),
            new ProductType("accessory", "Phụ kiện")
    };

    public static ProductType[] values() { return VALUES.clone(); }

    @Override
    public String toString() { return label; }
}
