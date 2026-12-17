CREATE TABLE users (
    id uuid PRIMARY KEY,
    email varchar(255) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role varchar(16) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE customers (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    email varchar(255),
    phone varchar(30),
    status varchar(16) NOT NULL,
    notes varchar(2000),
    created_at timestamp(6) with time zone NOT NULL,
    updated_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT uk_customers_email UNIQUE (email)
);
