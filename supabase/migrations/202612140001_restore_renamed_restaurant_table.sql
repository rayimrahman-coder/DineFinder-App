-- Keep the current app RPCs working after the outlet table is renamed.
BEGIN;

DO $repair$
DECLARE
    source_table regclass;
BEGIN
    IF to_regclass('public."Restaurant_data"') IS NOT NULL
       AND to_regclass('public.restaurant_data') IS NOT NULL THEN
        RAISE EXCEPTION 'Both Restaurant_data and restaurant_data exist. Choose the intended outlet table before applying this repair.';
    END IF;

    source_table := coalesce(
        to_regclass('public."Restaurant_data"'),
        to_regclass('public.restaurant_data')
    );

    IF source_table IS NULL THEN
        RAISE EXCEPTION 'No public table named Restaurant_data or restaurant_data was found.';
    END IF;

    IF EXISTS (
        SELECT FROM pg_class
        WHERE oid = to_regclass('public.apify_food_outlets')
          AND relkind <> 'v'
    ) THEN
        RAISE EXCEPTION 'public.apify_food_outlets already exists and is not a view. Check the table rename before applying this repair.';
    END IF;

    EXECUTE format(
        'CREATE OR REPLACE VIEW public.apify_food_outlets WITH (security_invoker = true) AS SELECT * FROM %s',
        source_table
    );
END;
$repair$;

-- Public access continues through the existing, restricted restaurant RPCs.
REVOKE ALL ON public.apify_food_outlets FROM PUBLIC, anon, authenticated;
NOTIFY pgrst, 'reload schema';

COMMIT;
