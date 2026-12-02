package com.mayanhvietnam.app.ui.common;

public interface MainNavigationHost {
    void navigateToCatalog(String productType, String searchKeyword, boolean usedOnly);
    void navigateToCart();
    void navigateToHome();
}
