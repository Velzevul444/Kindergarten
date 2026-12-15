INSERT INTO kindergarten_backend.study_group (id, name, active, created_at)
VALUES (gen_random_uuid(), 'Не распределена', TRUE, CURRENT_TIMESTAMP)
ON CONFLICT (name) DO NOTHING;

INSERT INTO kindergarten_backend.enrollment (
    id,
    external_code,
    child_full_name,
    parent_full_name,
    phone,
    email,
    address,
    group_id,
    status,
    priority_score,
    archived,
    has_medical_note,
    created_at,
    updated_at,
    version
)
SELECT
    gen_random_uuid(),
    'LEGACY-PUBLIC-' || e.id::text,
    e.child_name,
    p.name,
    p.phone,
    p.email,
    NULL,
    (SELECT id FROM kindergarten_backend.study_group WHERE name = 'Не распределена'),
    CASE e.status
        WHEN 'New' THEN 'NEW'
        WHEN 'Review' THEN 'REVIEW'
        WHEN 'Approved' THEN 'APPROVED'
        WHEN 'Rejected' THEN 'REJECTED'
        WHEN 'Enrolled' THEN 'ENROLLED'
        WHEN 'Cancelled' THEN 'ARCHIVED'
        ELSE NULL
    END,
    0,
    e.status = 'Cancelled',
    FALSE,
    e.created_at::timestamp,
    e.created_at::timestamp,
    0
FROM public.enrollments e
JOIN public.parents p ON p.id = e.parent_id
ON CONFLICT (external_code) DO NOTHING;
