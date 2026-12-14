package com.mayanhvietnam.desktop;

/** Những dịch vụ mà cửa sổ chính cung cấp cho các màn hình chức năng. */
interface AppContext {
    DatabaseClient client();

    UserSession session();

    StoreState store();

    /** Chạy tác vụ truy cập database ở luồng nền để giao diện không bị treo. */
    <T> void runAsync(String message, Task<T> task, Success<T> success);

    void setStatus(String message);

    void showError(Throwable error);

    void warn(String message);

    void info(String message);

    /** Chuyển sang một màn hình chức năng khác theo khóa menu. */
    void navigate(String screenKey);

    /** Mở màn hình Cửa hàng đã lọc sẵn theo loại sản phẩm / tình trạng máy cũ. */
    void browseShop(String productType, boolean usedOnly);

    /** Mở hộp thoại so sánh các sản phẩm đang chọn. */
    void openCompare();

    /** Cập nhật số lượng sản phẩm trên nút So sánh ở thanh tiêu đề. */
    void refreshCompareBadge();

    /** Quay về màn hình đăng nhập (dùng cho khách vãng lai muốn đăng nhập/đăng ký). */
    void openAuth();

    /** Cập nhật thông tin người dùng hiển thị trên thanh tiêu đề sau khi sửa hồ sơ. */
    void updateSession(UserSession session);

    /** Báo cho các màn hình khác biết dữ liệu đã thay đổi để tự tải lại ở lần mở tới. */
    void dataChanged();

    @FunctionalInterface interface Task<T> { T run() throws Exception; }
    @FunctionalInterface interface Success<T> { void accept(T value); }
}
