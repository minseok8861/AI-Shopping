-- The PowerShell wrapper supplies replace_catalog and --single-transaction.
\set ON_ERROR_STOP on
SET LOCAL lock_timeout = '5s';
SET LOCAL search_path = public, pg_catalog;
SELECT pg_advisory_xact_lock(418927301);

DO $local_database$
BEGIN
    IF current_database() !~ '^ai_shopping_local(_[a-z0-9_]+)?$' THEN
        RAISE EXCEPTION 'This initializer only supports ai_shopping_local databases';
    END IF;
END
$local_database$;

\if :replace_catalog
-- No CASCADE: references from another table must abort and roll back all changes.
DROP TABLE IF EXISTS public.product_variant;
DROP TABLE IF EXISTS public.product;
\else
DO $legacy_catalog$
BEGIN
    IF to_regclass('public.product') IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'product' AND column_name = 'product_code'
    ) THEN
        RAISE EXCEPTION 'Legacy product table found. Stop the app and use -ReplaceCatalog to replace test products after backup.';
    END IF;
END
$legacy_catalog$;
\endif

\ir 00_member_schema.sql
\ir 01_schema_postgresql.sql
