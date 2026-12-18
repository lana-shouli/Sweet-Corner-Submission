-- Keep one decoration per order item.
-- Existing comma-separated values retain their first listed decoration; NULL stays NULL.
BEGIN;

UPDATE public.order_item
SET decoration = btrim(split_part(decoration, ',', 1))
WHERE decoration IS NOT NULL
  AND position(',' IN decoration) > 0;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'public.order_item'::regclass
          AND conname = 'order_item_single_decoration_check'
    ) THEN
        ALTER TABLE public.order_item
            ADD CONSTRAINT order_item_single_decoration_check
            CHECK (decoration IS NULL OR position(',' IN decoration) = 0);
    END IF;
END
$$;

COMMIT;
