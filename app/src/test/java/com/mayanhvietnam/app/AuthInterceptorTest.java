package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.data.remote.AuthInterceptor;
import com.mayanhvietnam.app.data.remote.AuthInterceptor.SessionTokenStore;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class AuthInterceptorTest {

    private static class InMemoryTokenStore implements SessionTokenStore {
        String accessToken;
        String refreshToken;
        String userId;
        String email;
        int clearCount = 0;
        int saveCount = 0;

        InMemoryTokenStore(String accessToken, String refreshToken, String userId, String email) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
            this.userId = userId;
            this.email = email;
        }

        @Override
        public String getAccessToken() {
            return accessToken;
        }

        @Override
        public String getRefreshToken() {
            return refreshToken;
        }

        @Override
        public String getUserId() {
            return userId;
        }

        @Override
        public String getEmail() {
            return email;
        }

        @Override
        public void saveAuthSession(String accessToken, String refreshToken, String userId, String email) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
            this.userId = userId;
            this.email = email;
            this.saveCount++;
        }

        @Override
        public void clearAuthSession() {
            this.accessToken = null;
            this.refreshToken = null;
            this.userId = null;
            this.email = null;
            this.clearCount++;
        }
    }

    private MockWebServer server;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    @Test
    public void intercept_attachesUserBearerTokenAndApiKey() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("user-jwt-1", "refresh-1", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(200).setBody("[]"));
        Response resp = client.newCall(new Request.Builder().url(server.url("/rest/v1/orders")).build()).execute();
        assertEquals(200, resp.code());
        resp.close();

        RecordedRequest req = server.takeRequest();
        assertEquals("Bearer user-jwt-1", req.getHeader("Authorization"));
        assertTrue(req.getHeader("apikey") != null && !req.getHeader("apikey").isEmpty());
    }

    @Test
    public void intercept_on401_refreshesTokenAndRetriesRequest() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("expired-jwt", "refresh-1", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"msg\":\"expired\"}"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "{\"access_token\":\"fresh-jwt\",\"refresh_token\":\"refresh-2\",\"user\":{\"id\":\"u1\",\"email\":\"a@b.com\"}}"
        ));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("[{\"id\":1}]"));

        Response resp = client.newCall(new Request.Builder().url(server.url("/rest/v1/orders")).build()).execute();
        assertEquals(200, resp.code());
        resp.close();

        assertEquals("fresh-jwt", store.getAccessToken());
        assertEquals("refresh-2", store.getRefreshToken());
        assertEquals(1, store.saveCount);
        assertEquals(0, store.clearCount);

        RecordedRequest first = server.takeRequest();
        RecordedRequest refresh = server.takeRequest();
        RecordedRequest retried = server.takeRequest();
        assertEquals("/rest/v1/orders", first.getPath());
        assertEquals("/auth/v1/token?grant_type=refresh_token", refresh.getPath());
        assertEquals("Bearer fresh-jwt", retried.getHeader("Authorization"));
    }

    @Test
    public void intercept_refreshReturns400Or401_clearsSession() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("expired-jwt", "bad-refresh", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(400).setBody("{\"error\":\"invalid_grant\"}"));

        Response resp = client.newCall(new Request.Builder().url(server.url("/rest/v1/orders")).build()).execute();
        assertEquals(401, resp.code());
        resp.close();

        assertNull(store.getAccessToken());
        assertNull(store.getRefreshToken());
        assertEquals(1, store.clearCount);
    }

    @Test
    public void intercept_refreshReturns503Or429OrEmpty200_preservesSession() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("expired-jwt", "good-refresh", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(503).setBody("service unavailable"));

        Response resp503 = client.newCall(new Request.Builder().url(server.url("/rest/v1/orders")).build()).execute();
        assertEquals(401, resp503.code());
        resp503.close();

        assertEquals("expired-jwt", store.getAccessToken());
        assertEquals("good-refresh", store.getRefreshToken());
        assertEquals(0, store.clearCount);

        // 429 rate-limit also preserves session
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(429));
        Response resp429 = client.newCall(new Request.Builder().url(server.url("/rest/v1/orders")).build()).execute();
        assertEquals(401, resp429.code());
        resp429.close();
        assertEquals(0, store.clearCount);

        // Empty 200 body also preserves session
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
        Response respEmpty = client.newCall(new Request.Builder().url(server.url("/rest/v1/orders")).build()).execute();
        assertEquals(401, respEmpty.code());
        respEmpty.close();
        assertEquals(0, store.clearCount);
    }

    @Test
    public void intercept_authEndpoint401_doesNotTriggerRefresh() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("user-jwt", "refresh-1", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(401));
        Response resp = client.newCall(new Request.Builder()
                .url(server.url("/auth/v1/token?grant_type=password"))
                .build()).execute();
        assertEquals(401, resp.code());
        resp.close();

        assertEquals(1, server.getRequestCount());
        assertFalse(store.clearCount > 0);
    }

    @Test
    public void intercept_realExpiredJwt_proactivelyRefreshesWithout401RoundTrip() throws Exception {
        // Header: {"alg":"HS256","typ":"JWT"} -> eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9
        // Payload: {"sub":"u1","exp":1700000000} -> eyJzdWIiOiJ1MSIsImV4cCI6MTcwMDAwMDAwMH0
        String realExpiredJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"
                + ".eyJzdWIiOiJ1MSIsImV4cCI6MTcwMDAwMDAwMH0"
                + ".signature_stub";
        InMemoryTokenStore store = new InMemoryTokenStore(realExpiredJwt, "refresh-ok", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "{\"access_token\":\"fresh-jwt-proactive\",\"refresh_token\":\"refresh-next\",\"user\":{\"id\":\"u1\",\"email\":\"a@b.com\"}}"
        ));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("[{\"id\":7}]"));

        Response resp = client.newCall(new Request.Builder()
                .url(server.url("/rest/v1/orders"))
                .build()).execute();
        assertEquals(200, resp.code());
        resp.close();

        assertEquals(2, server.getRequestCount());
        RecordedRequest first = server.takeRequest();
        RecordedRequest second = server.takeRequest();
        assertEquals("/auth/v1/token?grant_type=refresh_token", first.getPath());
        assertEquals("/rest/v1/orders", second.getPath());
        assertEquals("Bearer fresh-jwt-proactive", second.getHeader("Authorization"));
    }

    @Test
    public void intercept_publicProductsEndpoint_retriesAsAnonWhenRefreshExpiresSession() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("expired-jwt", "dead-refresh", "u1", "a@b.com");
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(store))
                .build();

        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"message\":\"JWT expired\"}"));
        server.enqueue(new MockResponse().setResponseCode(400).setBody("{\"error\":\"invalid_grant\"}"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("[{\"id\":1,\"name\":\"Sony A7 IV\"}]"));

        Response resp = client.newCall(new Request.Builder()
                .url(server.url("/rest/v1/products?is_active=eq.true"))
                .build()).execute();
        assertEquals(200, resp.code());
        resp.close();

        assertNull(store.getAccessToken());
        assertEquals(1, store.clearCount);
        assertEquals(3, server.getRequestCount());
    }
}
