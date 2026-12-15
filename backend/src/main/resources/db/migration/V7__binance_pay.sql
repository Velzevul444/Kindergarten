ALTER TABLE public.enrollment_payments ADD COLUMN provider VARCHAR(20) NOT NULL DEFAULT 'yookassa';
ALTER TABLE public.enrollment_payments ADD COLUMN currency VARCHAR(10) NOT NULL DEFAULT 'RUB';
ALTER TABLE public.enrollment_payments ALTER COLUMN amount TYPE NUMERIC(20, 8);
