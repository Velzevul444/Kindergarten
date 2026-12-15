-- Vary only previously generated demo applications; preserve counts and real records.
BEGIN;
WITH demo AS (
 SELECT e.id, row_number() OVER(ORDER BY e.id) AS n
 FROM public.enrollments e JOIN public.parents p ON p.id=e.parent_id
 WHERE e.child_name='Демо ребёнок '||e.id AND p.email LIKE 'forecast-demo-%@example.invalid'
), slots AS (
 SELECT ARRAY[0,0,1,4,4,4,7,9,12,12,13,16,16,16,16,19,21,24,24,25,28,28,28,28,28,30,31,31,32,33,33,34,35,35] AS months
)
UPDATE public.enrollments e SET created_at=(date_trunc('month',CURRENT_DATE)-interval '36 months'
 +make_interval(months=>slots.months[1+((demo.n-1)%34)::integer])
 +make_interval(days=>3+((demo.n*7)%23)::integer))::date
FROM demo,slots WHERE e.id=demo.id;
COMMIT;
