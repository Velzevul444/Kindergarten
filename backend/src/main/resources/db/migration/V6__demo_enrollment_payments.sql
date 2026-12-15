CREATE TABLE public.demo_enrollment_payments (
    id UUID PRIMARY KEY,
    enrollment_id INTEGER NOT NULL UNIQUE,
    amount NUMERIC(12, 2) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_demo_enrollment_payment_enrollment
        FOREIGN KEY (enrollment_id) REFERENCES public.enrollments(id)
);
