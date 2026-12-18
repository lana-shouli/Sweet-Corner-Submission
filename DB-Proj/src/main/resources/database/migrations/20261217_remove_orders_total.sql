-- The order total is derived from subtotal and discount, so it is not stored.
ALTER TABLE public.orders
    DROP COLUMN IF EXISTS total;
