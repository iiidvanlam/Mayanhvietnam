package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.util.FilterQueryBuilder;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;

public class FilterQueryBuilderTest {

    @Test
    public void buildProductQuery_defaultParameters_includesActiveAndDefaultSort() {
        Map<String, String> params = FilterQueryBuilder.buildProductQuery(
                null, "all", null, null, null, 0L, 0L,
                FilterQueryBuilder.CONDITION_ALL, FilterQueryBuilder.SORT_DEFAULT
        );

        assertEquals("eq.true", params.get("is_active"));
        assertEquals("is_featured.desc,id.asc", params.get("order"));
        assertFalse(params.containsKey("product_type"));
        assertFalse(params.containsKey("brand_id"));
    }

    @Test
    public void buildProductQuery_withSearchTypeBrandsAndBoundedPrice() {
        Map<String, String> params = FilterQueryBuilder.buildProductQuery(
                "Sony A7",
                "camera",
                11L,
                Arrays.asList(1L, 2L, 4L),
                "Mirrorless",
                20_000_000L,
                50_000_000L,
                FilterQueryBuilder.CONDITION_NEW_ONLY,
                FilterQueryBuilder.SORT_OFFICIAL_ASC
        );

        assertEquals("(name.ilike.*Sony A7*,sku.ilike.*Sony A7*)", params.get("or"));
        assertEquals("eq.camera", params.get("product_type"));
        assertEquals("eq.11", params.get("category_id"));
        assertEquals("in.(1,2,4)", params.get("brand_id"));
        assertEquals("eq.Mirrorless", params.get("sub_type"));
        assertEquals("gt.0", params.get("stock_quantity"));
        assertEquals("(official_price.gte.20000000,official_price.lte.50000000)", params.get("and"));
        assertEquals("official_price.asc", params.get("order"));
    }

    @Test
    public void buildProductQuery_usedConditionAndAllSortModes() {
        Map<String, String> usedQuery = FilterQueryBuilder.buildProductQuery(
                "", "lens", null, Collections.singletonList(5L), "all",
                0L, 100_000_000L, FilterQueryBuilder.CONDITION_USED_ONLY,
                FilterQueryBuilder.SORT_OFFICIAL_DESC
        );
        assertEquals("gt.0", usedQuery.get("used_count"));
        assertEquals("official_price.desc", usedQuery.get("order"));
        assertFalse(usedQuery.containsKey("official_price"));

        Map<String, String> importAsc = FilterQueryBuilder.buildProductQuery(
                null, null, null, null, null, 0L, 0L,
                FilterQueryBuilder.CONDITION_ALL, FilterQueryBuilder.SORT_IMPORT_ASC
        );
        assertTrue(importAsc.get("order").startsWith("import_price.asc"));

        Map<String, String> importDesc = FilterQueryBuilder.buildProductQuery(
                null, null, null, null, null, 0L, 0L,
                FilterQueryBuilder.CONDITION_ALL, FilterQueryBuilder.SORT_IMPORT_DESC
        );
        assertTrue(importDesc.get("order").startsWith("import_price.desc"));

        for (String expandedType : Arrays.asList("video_camera", "action_camera", "flycam", "studio")) {
            Map<String, String> typeQuery = FilterQueryBuilder.buildProductQuery(
                    null, expandedType, null, null, "Gimbal", 0L, 0L,
                    FilterQueryBuilder.CONDITION_ALL, FilterQueryBuilder.SORT_DEFAULT
            );
            assertEquals("eq." + expandedType, typeQuery.get("product_type"));
            assertEquals("eq.Gimbal", typeQuery.get("sub_type"));
        }
    }

    @Test
    public void sanitizePostgRestSearch_stripsReservedOperatorsSafely() {
        assertEquals("Sony A7 IV 50mm", FilterQueryBuilder.sanitizePostgRestSearch("Sony (A7 IV), *50mm*%"));
        assertEquals("", FilterQueryBuilder.sanitizePostgRestSearch("(),.*%\\\"'"));
        assertEquals("", FilterQueryBuilder.sanitizePostgRestSearch(null));

        Map<String, String> query = FilterQueryBuilder.buildProductQuery(
                "Canon (R6), *Mark II*", null, null, null, null, 0L, 0L,
                FilterQueryBuilder.CONDITION_ALL, FilterQueryBuilder.SORT_DEFAULT
        );
        assertEquals("(name.ilike.*Canon R6 Mark II*,sku.ilike.*Canon R6 Mark II*)", query.get("or"));
    }

    @Test
    public void buildProductQuery_usedOnlyBoundedPriceFiltersMinUsedPrice() {
        Map<String, String> usedBounded = FilterQueryBuilder.buildProductQuery(
                null, null, null, null, null, 10_000_000L, 35_000_000L,
                FilterQueryBuilder.CONDITION_USED_ONLY, FilterQueryBuilder.SORT_DEFAULT
        );
        assertEquals("gt.0", usedBounded.get("used_count"));
        assertEquals("(min_used_price.gte.10000000,min_used_price.lte.35000000)", usedBounded.get("and"));
        assertFalse(usedBounded.containsKey("official_price"));
    }
}
