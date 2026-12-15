CREATE TABLE public.android_enrollment_payments (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL UNIQUE,
    provider_payment_id VARCHAR(100) UNIQUE,
    idempotence_key VARCHAR(36) NOT NULL UNIQUE,
    amount NUMERIC(20, 8) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    status VARCHAR(30) NOT NULL,
    provider VARCHAR(20) NOT NULL DEFAULT 'bybit',
    confirmation_url TEXT,
    qr_content TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_android_enrollment_payment
        FOREIGN KEY (enrollment_id)
        REFERENCES kindergarten_backend.enrollment(id)
);
