-- Keep at most one manager without storing a sentinel column.
-- Run once against Sweet_Corner; the unique constant index enforces the singleton rule.
BEGIN;

CREATE UNIQUE INDEX IF NOT EXISTS manager_singleton_uidx
    ON public.manager ((1));

ALTER TABLE public.manager
    DROP COLUMN IF EXISTS manager_limit;

COMMIT;
