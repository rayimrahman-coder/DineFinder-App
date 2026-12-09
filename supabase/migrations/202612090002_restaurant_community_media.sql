-- Signed-in users can contribute JPEGs to existing restaurant profiles.
-- Storage metadata links each upload to its restaurant, with no separately writable profile row.
BEGIN;
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('restaurant-community-media', 'restaurant-community-media', true, 8388608, ARRAY['image/jpeg'])
ON CONFLICT (id) DO UPDATE SET public = excluded.public,
 file_size_limit = excluded.file_size_limit, allowed_mime_types = excluded.allowed_mime_types;

CREATE OR REPLACE FUNCTION public.accepts_community_restaurant_media(object_path text)
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path = ''
AS $guard$
 SELECT EXISTS (
   SELECT FROM public.apify_food_outlets r
   WHERE r.id::text = split_part(object_path, '/', 1)
     AND r.business_status IN ('OPERATIONAL','TEMPORARILY_CLOSED')
     AND object_path ~ '^[0-9a-f-]{36}/(profile|menu)/[0-9a-f-]{36}[.]jpg$'
 );
$guard$;
REVOKE ALL ON FUNCTION public.accepts_community_restaurant_media(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.accepts_community_restaurant_media(text) TO authenticated;

DROP POLICY IF EXISTS "DineFinder signed-in restaurant image upload" ON storage.objects;
CREATE POLICY "DineFinder signed-in restaurant image upload"
ON storage.objects FOR INSERT TO authenticated
WITH CHECK (bucket_id = 'restaurant-community-media'
 AND (SELECT auth.uid()) IS NOT NULL
 AND public.accepts_community_restaurant_media(name));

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
  'community_photo_path', (SELECT o.name FROM storage.objects o
    WHERE o.bucket_id = 'restaurant-community-media'
      AND o.name LIKE r.id::text || '/profile/%'
    ORDER BY o.created_at DESC, o.name LIMIT 1),
  'community_menu_paths', coalesce((SELECT jsonb_agg(m.name ORDER BY m.created_at DESC, m.name)
    FROM (SELECT o.name, o.created_at FROM storage.objects o
      WHERE o.bucket_id = 'restaurant-community-media'
        AND o.name LIKE r.id::text || '/menu/%'
      ORDER BY o.created_at DESC, o.name LIMIT 12) m),'[]'::jsonb),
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
