-- Add public menu image URLs to restaurant profile responses.
BEGIN;
ALTER TABLE public.apify_food_outlets
  ADD COLUMN IF NOT EXISTS menu_image_urls jsonb NOT NULL DEFAULT '[]'::jsonb;

CREATE OR REPLACE FUNCTION public.apify_restaurant_profile_details(restaurant_id uuid)
RETURNS jsonb LANGUAGE sql STABLE SECURITY DEFINER SET search_path = ''
AS $profile$
 SELECT jsonb_build_object(
  'photo_url',coalesce(nullif(r.photo_url,''),
    (SELECT p.value FROM jsonb_array_elements_text(CASE WHEN jsonb_typeof(to_jsonb(r)->'photo_urls')='array'
     THEN to_jsonb(r)->'photo_urls' ELSE '[]'::jsonb END) p(value) WHERE p.value LIKE 'https://%' LIMIT 1)),
  'menu_image_urls',coalesce((SELECT jsonb_agg(menu.url ORDER BY menu.ordinality) FROM (
    SELECT image.value AS url, image.ordinality
    FROM jsonb_array_elements_text(CASE WHEN jsonb_typeof(r.menu_image_urls)='array'
      THEN r.menu_image_urls ELSE '[]'::jsonb END) WITH ORDINALITY image(value,ordinality)
    WHERE image.value LIKE 'https://%' AND length(image.value) <= 4096
    ORDER BY image.ordinality LIMIT 12
  ) menu),'[]'::jsonb),
  'review_count',to_jsonb(r)->'review_count',
  'score_counts',jsonb_strip_nulls(jsonb_build_object(
    '1',to_jsonb(r)->'review_distribution'->'oneStar','2',to_jsonb(r)->'review_distribution'->'twoStar',
    '3',to_jsonb(r)->'review_distribution'->'threeStar','4',to_jsonb(r)->'review_distribution'->'fourStar',
    '5',to_jsonb(r)->'review_distribution'->'fiveStar')),
  'location_reviews_link',null,
  'reviews',coalesce((SELECT jsonb_agg(v.review ORDER BY v.ordinality) FROM (
    SELECT e.ordinality, jsonb_build_object(
      'id',coalesce(nullif(e.value->>'reviewId',''),r.id::text||':'||e.ordinality::text),
      'author',left(coalesce(nullif(btrim(e.value->>'name'),''),'Diner'),160),
      'rating',CASE WHEN e.value->>'stars' IN ('1','2','3','4','5')
         THEN (e.value->>'stars')::integer ELSE null END,
      'text',left(coalesce(nullif(btrim(e.value->>'text'),''),e.value->>'textTranslated'),5000)
    ) AS review
    FROM jsonb_array_elements(CASE WHEN jsonb_typeof(to_jsonb(r)->'reviews')='array'
     THEN to_jsonb(r)->'reviews' ELSE '[]'::jsonb END) WITH ORDINALITY e(value,ordinality)
    WHERE coalesce(nullif(btrim(e.value->>'text'),''),nullif(btrim(e.value->>'textTranslated'),'')) IS NOT NULL
    ORDER BY e.ordinality LIMIT 10
   ) v),'[]'::jsonb)
 ) FROM public.apify_food_outlets r WHERE r.id=$1
 AND r.business_status IN ('OPERATIONAL','TEMPORARILY_CLOSED');
$profile$;
REVOKE ALL ON FUNCTION public.apify_restaurant_profile_details(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.apify_restaurant_profile_details(uuid) TO anon, authenticated;
NOTIFY pgrst, 'reload schema';
COMMIT;
