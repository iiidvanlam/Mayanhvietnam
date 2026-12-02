package com.mayanhvietnam.app.data.remote;

import com.mayanhvietnam.app.BuildConfig;

public final class SupabaseConfig {
    private SupabaseConfig() {}

    public static String getBaseUrl() {
        String url = BuildConfig.SUPABASE_URL;
        if (url == null || url.trim().isEmpty()) {
            return "https://fbgppeqpsipqxuneoiie.supabase.co/";
        }
        url = url.trim();
        return url.endsWith("/") ? url : (url + "/");
    }

    public static String getAnonKey() {
        String key = BuildConfig.SUPABASE_ANON_KEY;
        return key != null ? key.trim() : "";
    }

    public static String getPublicStorageUrl(String bucket, String objectPath) {
        String safeBucket = bucket != null ? bucket.trim().replaceAll("^/+|/+$", "") : "";
        String safePath = objectPath != null ? objectPath.trim().replaceAll("^/+", "") : "";
        return getBaseUrl() + "storage/v1/object/public/" + safeBucket + "/" + safePath;
    }
}
