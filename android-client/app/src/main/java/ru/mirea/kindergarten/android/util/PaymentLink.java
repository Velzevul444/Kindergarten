package ru.mirea.kindergarten.android.util;

import java.net.URI;

public final class PaymentLink {
    private PaymentLink() {}

    public static URI validate(String value) {
        try {
            URI uri = URI.create(value);
            boolean web = "https".equals(uri.getScheme())
                    && ("bybit.com".equals(uri.getHost()) || "www.bybit.com".equals(uri.getHost()));
            boolean app = "bybitapp".equals(uri.getScheme())
                    && "open".equals(uri.getHost())
                    && "/route".equals(uri.getPath());
            if ((!web && !app) || uri.getUserInfo() != null) {
                throw new IllegalArgumentException("Сервер вернул некорректный адрес оплаты.");
            }
            return uri;
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Сервер вернул некорректный адрес оплаты.", error);
        }
    }
}
