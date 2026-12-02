package com.mayanhvietnam.app.data.remote;

import android.content.Context;
import com.mayanhvietnam.app.BuildConfig;
import com.mayanhvietnam.app.data.local.SessionManager;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class SupabaseClient {
    private static volatile SupabaseClient instance;
    private final SupabaseApiService apiService;
    private final SessionManager sessionManager;

    private SupabaseClient(Context context) {
        this.sessionManager = SessionManager.getInstance(context.getApplicationContext());

        OkHttpClient.Builder clientBuilder = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(sessionManager))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS);

        if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            logging.redactHeader("Authorization");
            logging.redactHeader("apikey");
            clientBuilder.addInterceptor(logging);
        }

        OkHttpClient okHttpClient = clientBuilder.build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(SupabaseConfig.getBaseUrl())
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        this.apiService = retrofit.create(SupabaseApiService.class);
    }

    public static SupabaseClient getInstance(Context context) {
        if (instance == null) {
            synchronized (SupabaseClient.class) {
                if (instance == null) {
                    instance = new SupabaseClient(context);
                }
            }
        }
        return instance;
    }

    public SupabaseApiService getApi() {
        return apiService;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }
}
