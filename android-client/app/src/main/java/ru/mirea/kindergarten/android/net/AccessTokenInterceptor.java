package ru.mirea.kindergarten.android.net;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Response;
import ru.mirea.kindergarten.android.security.SessionManager;

public final class AccessTokenInterceptor implements Interceptor {
    private final SessionManager session;

    public AccessTokenInterceptor(SessionManager session) {
        this.session = session;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        okhttp3.Request.Builder request = chain.request().newBuilder();
        String token = session.accessToken();
        if (token != null && !token.trim().isEmpty()) {
            request.header("Authorization", "Bearer " + token);
        }
        return chain.proceed(request.build());
    }
}
