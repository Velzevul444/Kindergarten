package ru.mirea.kindergarten.android.net;

import java.io.IOException;
import java.util.UUID;

import okhttp3.Interceptor;
import okhttp3.Response;

public final class CorrelationIdInterceptor implements Interceptor {
    @Override
    public Response intercept(Chain chain) throws IOException {
        okhttp3.Request request = chain.request().newBuilder()
                .header("X-Correlation-ID", UUID.randomUUID().toString())
                .build();
        return chain.proceed(request);
    }
}
