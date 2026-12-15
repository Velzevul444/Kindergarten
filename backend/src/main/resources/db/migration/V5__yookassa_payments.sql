CREATE TABLE public.enrollment_payments (
    id UUID PRIMARY KEY,
    enrollment_id INTEGER NOT NULL UNIQUE,
    provider_payment_id VARCHAR(100) UNIQUE,
    idempotence_key VARCHAR(36) NOT NULL UNIQUE,
    amount NUMERIC(12, 2) NOT NULL,
    status VARCHAR(30) NOT NULL,
    confirmation_url TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_enrollment_payment_enrollment
        FOREIGN KEY (enrollment_id) REFERENCES public.enrollments(id)
);
