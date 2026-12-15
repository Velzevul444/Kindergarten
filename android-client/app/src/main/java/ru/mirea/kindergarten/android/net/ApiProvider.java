package ru.mirea.kindergarten.android.net;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ru.mirea.kindergarten.android.BuildConfig;
import ru.mirea.kindergarten.android.security.SessionManager;

public final class ApiProvider {
    private final KindergartenApi api;

    public ApiProvider(SessionManager session) {
        String baseUrl = BuildConfig.API_BASE_URL;
        if (!baseUrl.endsWith("/")) baseUrl += "/";

        OkHttpClient publicClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(new CorrelationIdInterceptor())
                .build();
        KindergartenApi publicApi = retrofit(baseUrl, publicClient).create(KindergartenApi.class);

        OkHttpClient authenticatedClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .addInterceptor(new CorrelationIdInterceptor())
                .addInterceptor(new AccessTokenInterceptor(session))
                .authenticator(new SessionAuthenticator(session, publicApi))
                .build();
        api = retrofit(baseUrl, authenticatedClient).create(KindergartenApi.class);
    }

    public KindergartenApi api() {
        return api;
    }

    private Retrofit retrofit(String baseUrl, OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }
}
