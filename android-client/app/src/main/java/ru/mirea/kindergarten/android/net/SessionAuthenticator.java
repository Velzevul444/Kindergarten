package ru.mirea.kindergarten.android.net;

import java.io.IOException;

import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import ru.mirea.kindergarten.android.model.Models;
import ru.mirea.kindergarten.android.security.SessionManager;

public final class SessionAuthenticator implements Authenticator {
    private final SessionManager session;
    private final KindergartenApi publicApi;

    public SessionAuthenticator(SessionManager session, KindergartenApi publicApi) {
        this.session = session;
        this.publicApi = publicApi;
    }

    @Override
    public Request authenticate(Route route, Response response) throws IOException {
        if (response.request().header("Authorization") == null) return null;
        String path = response.request().url().encodedPath();
        if (path.endsWith("/auth/login") || path.endsWith("/auth/refresh")) return null;
        if (responseCount(response) >= 2) {
            session.expire();
            return null;
        }

        synchronized (session) {
            String previousAccess = bearer(response.request());
            String currentAccess = session.accessToken();
            if (currentAccess != null && !currentAccess.equals(previousAccess)) {
                return response.request().newBuilder()
                        .header("Authorization", "Bearer " + currentAccess)
                        .build();
            }

            String refreshToken;
            try {
                refreshToken = session.refreshToken();
            } catch (SessionManager.SessionStorageException error) {
                session.expire();
                return null;
            }
            if (refreshToken == null || refreshToken.trim().isEmpty()) {
                session.expire();
                return null;
            }

            retrofit2.Response<Models.AuthResponse> refreshed;
            try {
                refreshed = publicApi.refresh(new Models.RefreshRequest(refreshToken)).execute();
            } catch (IOException error) {
                session.expire();
                return null;
            }
            if (!refreshed.isSuccessful() || refreshed.body() == null) {
                session.expire();
                return null;
            }
            Models.AuthResponse tokens = refreshed.body();
            try {
                session.saveTokens(tokens.accessToken, tokens.refreshToken);
            } catch (SessionManager.SessionStorageException | IllegalStateException error) {
                session.expire();
                return null;
            }
            return response.request().newBuilder()
                    .header("Authorization", "Bearer " + tokens.accessToken)
                    .build();
        }
    }

    private int responseCount(Response response) {
        int count = 1;
        while ((response = response.priorResponse()) != null) count++;
        return count;
    }

    private String bearer(Request request) {
        String header = request.header("Authorization");
        return header == null || !header.startsWith("Bearer ") ? null : header.substring(7);
    }
}
