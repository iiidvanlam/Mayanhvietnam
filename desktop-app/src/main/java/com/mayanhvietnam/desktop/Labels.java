package com.mayanhvietnam.desktop;

import java.util.LinkedHashMap;
import java.util.Map;

/** Chuyển mã trạng thái và phân loại trong database sang nhãn tiếng Việt để hiển thị. */
final class Labels {
    static final Map<String, String> ORDER_STATUS = new LinkedHashMap<>();
    static final Map<String, String> PAYMENT_STATUS = new LinkedHashMap<>();
    static final Map<String, String> PAYMENT_METHOD = new LinkedHashMap<>();
    static final Map<String, String> ROLE = new LinkedHashMap<>();
    static final Map<String, String> SUB_TYPES = new LinkedHashMap<>();
    static final String[] USED_GRADES = {
            "Mới 100%",
            "Like new",
            "Ngoại hình Đẹp",
            "Ngoại hình Khá",
            "Trung bình, hoạt động tốt"
    };

    static {
        ORDER_STATUS.put("pending", "Chờ xác nhận");
        ORDER_STATUS.put("confirmed", "Đã xác nhận");
        ORDER_STATUS.put("shipping", "Đang giao");
        ORDER_STATUS.put("completed", "Hoàn tất");
        ORDER_STATUS.put("cancelled", "Đã hủy");

        PAYMENT_STATUS.put("unpaid", "Chưa thanh toán");
        PAYMENT_STATUS.put("pending_qr", "Chờ chuyển khoản QR");
        PAYMENT_STATUS.put("pending_vnpay", "Chờ chuyển khoản");
        PAYMENT_STATUS.put("deposit_paid", "Đã đặt cọc");
        PAYMENT_STATUS.put("paid", "Đã thanh toán");
        PAYMENT_STATUS.put("failed", "Thanh toán lỗi");
        PAYMENT_STATUS.put("refunded", "Đã hoàn tiền");
        PAYMENT_STATUS.put("review_required", "Cần đối soát");

        PAYMENT_METHOD.put("COD", "Tiền mặt (COD)");
        PAYMENT_METHOD.put("BANK_TRANSFER", "Chuyển khoản (QR)");
        PAYMENT_METHOD.put("INSTALLMENT", "Trả góp");
        PAYMENT_METHOD.put("MOMO_PAYLATER", "MoMo trả sau");
        PAYMENT_METHOD.put("VNPAY", "Chuyển khoản QR");

        ROLE.put("guest", "Khách vãng lai");
        ROLE.put("customer", "Khách hàng");
        ROLE.put("staff", "Nhân viên");
        ROLE.put("admin", "Quản trị viên");

        SUB_TYPES.put("Mirrorless", "Mirrorless");
        SUB_TYPES.put("DSLR", "DSLR");
        SUB_TYPES.put("Compact", "Compact");
        SUB_TYPES.put("Film", "Film & Instax");
        SUB_TYPES.put("Zoom", "Ống kính Zoom");
        SUB_TYPES.put("Prime", "Ống kính Prime");
        SUB_TYPES.put("Cinema", "Ống kính Cinema");
        SUB_TYPES.put("Mount", "Ngàm chuyển (Mount)");
        SUB_TYPES.put("Camcorder", "Máy quay phim");
        SUB_TYPES.put("ActionCam", "Action Camera");
        SUB_TYPES.put("Flycam", "Flycam / Drone");
        SUB_TYPES.put("Gimbal", "Gimbal chống rung");
        SUB_TYPES.put("StudioLight", "Đèn Studio / LED");
        SUB_TYPES.put("Flash", "Đèn Flash");
        SUB_TYPES.put("Microphone", "Micro thu âm");
        SUB_TYPES.put("SDCard", "Thẻ nhớ (SDCard)");
        SUB_TYPES.put("Battery", "Pin & Sạc");
        SUB_TYPES.put("Tripod", "Chân máy (Tripod)");
        SUB_TYPES.put("Bag", "Túi / Balo");
        SUB_TYPES.put("Filter", "Kính lọc (Filter)");
        SUB_TYPES.put("Cage", "SmallRig / Cage");
        SUB_TYPES.put("DryCabinet", "Tủ chống ẩm");
    }

    private Labels() {}

    static String orderStatus(String code) { return ORDER_STATUS.getOrDefault(code, code); }
    static String paymentStatus(String code) { return PAYMENT_STATUS.getOrDefault(code, code); }
    static String paymentMethod(String code) { return PAYMENT_METHOD.getOrDefault(code, code); }
    static String role(String code) { return ROLE.getOrDefault(code, code == null ? "" : code); }
    static String subType(String code) { return SUB_TYPES.getOrDefault(code, code == null ? "" : code); }

    static String productType(String code) {
        for (ProductType type : ProductType.values()) {
            if (type.value().equals(code)) return type.label();
        }
        return code == null ? "" : code;
    }
}
