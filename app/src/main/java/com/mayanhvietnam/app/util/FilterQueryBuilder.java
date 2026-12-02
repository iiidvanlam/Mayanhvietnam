package com.mayanhvietnam.app.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Xây dựng bộ tham số truy vấn PostgREST (/rest/v1/products) bám sát bộ lọc của mayanhvietnam.com:
 * - Tìm kiếm tên/SKU (sanitize ký tự toán tử PostgREST để tránh HTTP 400)
 * - Danh mục / Loại sản phẩm / Phân loại con (Mirrorless, DSLR, Compact...)
 * - Chọn nhiều hãng sản xuất
 * - Khoảng giá (lọc theo min_used_price khi ở chế độ Chỉ hàng cũ, ngược lại official_price)
 * - Tình trạng (Tất cả / Chỉ hàng mới / Chỉ hàng cũ)
 * - 5 tùy chọn sắp xếp giống hệt mayanhvietnam.com
 */
public final class FilterQueryBuilder {

    public static final int SORT_DEFAULT = 0;
    public static final int SORT_OFFICIAL_ASC = 1;
    public static final int SORT_OFFICIAL_DESC = 2;
    public static final int SORT_IMPORT_ASC = 3;
    public static final int SORT_IMPORT_DESC = 4;

    public static final String CONDITION_ALL = "all";
    public static final String CONDITION_NEW_ONLY = "new";
    public static final String CONDITION_USED_ONLY = "used";

    private FilterQueryBuilder() {}

    /**
     * Loại bỏ các ký tự cú pháp PostgREST (ngoặc, dấu phẩy, wildcard, backslash) khỏi từ khóa tìm kiếm.
     */
    public static String sanitizePostgRestSearch(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[(),.*%\\\\\"']+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static Map<String, String> buildProductQuery(
            String searchKeyword,
            String productType,
            Long categoryId,
            List<Long> brandIds,
            String subType,
            long minPriceVnd,
            long maxPriceVnd,
            String conditionMode,
            int sortMode
    ) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("select", "*,brands(id,name,slug),categories(id,name,slug)");
        params.put("is_active", "eq.true");

        String cleanSearch = sanitizePostgRestSearch(searchKeyword);
        if (!cleanSearch.isEmpty()) {
            params.put("or", "(name.ilike.*" + cleanSearch + "*,sku.ilike.*" + cleanSearch + "*)");
        }

        if (productType != null && !productType.trim().isEmpty() && !"all".equalsIgnoreCase(productType)) {
            params.put("product_type", "eq." + productType.trim());
        }

        if (categoryId != null && categoryId > 0) {
            params.put("category_id", "eq." + categoryId);
        }

        if (brandIds != null && !brandIds.isEmpty()) {
            StringBuilder sb = new StringBuilder("in.(");
            for (int i = 0; i < brandIds.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(brandIds.get(i));
            }
            sb.append(")");
            params.put("brand_id", sb.toString());
        }

        if (subType != null && !subType.trim().isEmpty() && !"all".equalsIgnoreCase(subType)) {
            params.put("sub_type", "eq." + subType.trim());
        }

        boolean usedOnly = CONDITION_USED_ONLY.equalsIgnoreCase(conditionMode);
        if (CONDITION_NEW_ONLY.equalsIgnoreCase(conditionMode)) {
            params.put("stock_quantity", "gt.0");
        } else if (usedOnly) {
            params.put("used_count", "gt.0");
        }

        String priceColumn = usedOnly ? "min_used_price" : "official_price";
        if (minPriceVnd > 0 && maxPriceVnd > 0 && maxPriceVnd < 100_000_000L) {
            params.put("and", "(" + priceColumn + ".gte." + minPriceVnd + "," + priceColumn + ".lte." + maxPriceVnd + ")");
        } else if (minPriceVnd > 0) {
            params.put(priceColumn, "gte." + minPriceVnd);
        } else if (maxPriceVnd > 0 && maxPriceVnd < 100_000_000L) {
            params.put(priceColumn, "lte." + maxPriceVnd);
        }

        switch (sortMode) {
            case SORT_OFFICIAL_ASC:
                params.put("order", "official_price.asc");
                break;
            case SORT_OFFICIAL_DESC:
                params.put("order", "official_price.desc");
                break;
            case SORT_IMPORT_ASC:
                params.put("order", "import_price.asc.nullslast,official_price.asc");
                break;
            case SORT_IMPORT_DESC:
                params.put("order", "import_price.desc.nullslast,official_price.desc");
                break;
            case SORT_DEFAULT:
            default:
                params.put("order", "is_featured.desc,id.asc");
                break;
        }

        return params;
    }
}
