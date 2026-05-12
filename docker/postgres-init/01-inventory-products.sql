-- Banco criado por POSTGRES_DB; usuário inicial é o de serviço (debezium).
CREATE TABLE IF NOT EXISTS public.products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(512),
    price NUMERIC(10, 2)
);

ALTER TABLE public.products REPLICA IDENTITY FULL;

ALTER ROLE debezium WITH REPLICATION;

GRANT USAGE ON SCHEMA public TO debezium;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
