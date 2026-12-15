CREATE TABLE public.parents (
    id INTEGER PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    phone VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE public.enrollments (
    id INTEGER PRIMARY KEY,
    child_name VARCHAR(100) NOT NULL,
    parent_id INTEGER NOT NULL,
    created_at DATE NOT NULL,
    status VARCHAR(30) NOT NULL,
    CONSTRAINT fk_enrollment_parent FOREIGN KEY (parent_id) REFERENCES public.parents(id),
    CONSTRAINT chk_enrollment_status CHECK (
        status IN ('New', 'Review', 'Approved', 'Rejected', 'Enrolled', 'Cancelled')
    )
);

CREATE TABLE public.app_users (
    id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO public.parents (id, name, email, phone) VALUES
    (1, 'Ivan', 'ivan@i', '88005353535'),
    (2, 'Anna', 'anna@i', '88005353536'),
    (3, 'Petr', 'petr@i', '88005353537'),
    (4, 'Maria', 'maria@i', '88005353538'),
    (5, 'Olga', 'olga@i', '88005353539');

INSERT INTO public.enrollments (id, child_name, parent_id, created_at, status) VALUES
    (1, 'Masha', 1, CURRENT_DATE, 'New'),
    (2, 'Sasha', 2, CURRENT_DATE - 1, 'Review'),
    (3, 'Dima', 3, CURRENT_DATE - 2, 'Approved'),
    (4, 'Lena', 4, CURRENT_DATE - 3, 'Rejected'),
    (5, 'Nikita', 5, CURRENT_DATE - 4, 'Enrolled'),
    (6, 'Katya', 1, CURRENT_DATE - 5, 'New'),
    (7, 'Misha', 2, CURRENT_DATE - 6, 'Review'),
    (8, 'Sofia', 3, CURRENT_DATE - 7, 'Approved'),
    (9, 'Artem', 4, CURRENT_DATE - 8, 'New'),
    (10, 'Nina', 5, CURRENT_DATE - 9, 'Cancelled');

UPDATE kindergarten_backend.user_roles SET role = 'EDITOR' WHERE role = 'ADMIN';
