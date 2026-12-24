-- Safe, idempotent migration adding optional collection ownership and expected vector dimension tracking.
CREATE TABLE IF NOT EXISTS public.document_collections (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_document_collections_name_lower
    ON public.document_collections (LOWER(name));

ALTER TABLE public.document_collections
    ADD COLUMN IF NOT EXISTS owner_email VARCHAR(320);

ALTER TABLE public.document_collections
    ADD COLUMN IF NOT EXISTS expected_dimensions INTEGER NOT NULL DEFAULT 768;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_document_collections_expected_dimensions'
    ) THEN
        ALTER TABLE public.document_collections
            ADD CONSTRAINT chk_document_collections_expected_dimensions
            CHECK (expected_dimensions > 0);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_document_collections_owner_email
    ON public.document_collections (LOWER(owner_email))
    WHERE owner_email IS NOT NULL;
