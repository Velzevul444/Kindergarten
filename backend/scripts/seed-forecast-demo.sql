-- Explicitly invoked demo data, not an automatic production migration.
-- Repeatable: preserves existing records and tops up each table to 50.
BEGIN;
LOCK TABLE public.parents, public.enrollments IN EXCLUSIVE MODE;
DO $$
DECLARE
  needed integer;
  next_id integer;
  parent_ids integer[];
BEGIN
  SELECT greatest(0,50-count(*)) INTO needed FROM public.parents;
  SELECT coalesce(max(id),0)+1 INTO next_id FROM public.parents;
  FOR i IN 1..needed LOOP
    INSERT INTO public.parents(id,name,email,phone)
    VALUES(next_id,'Демо родитель '||next_id,'forecast-demo-'||next_id||'@example.invalid','DEMO-'||next_id);
    next_id := next_id+1;
  END LOOP;
  SELECT array_agg(id ORDER BY id) INTO parent_ids FROM public.parents WHERE email LIKE 'forecast-demo-%@example.invalid';
  IF parent_ids IS NULL THEN SELECT array_agg(id ORDER BY id) INTO parent_ids FROM public.parents; END IF;
  SELECT greatest(0,50-count(*)) INTO needed FROM public.enrollments;
  SELECT coalesce(max(id),0)+1 INTO next_id FROM public.enrollments;
  FOR i IN 1..needed LOOP
    INSERT INTO public.enrollments(id,child_name,parent_id,created_at,status)
    VALUES(next_id,'Демо ребёнок '||next_id,parent_ids[1+(i-1)%array_length(parent_ids,1)],
      (date_trunc('month',CURRENT_DATE)-interval '36 months'
       + make_interval(months => floor((i-1)*35.0/greatest(1,needed-1))::integer)
       + make_interval(days => 3+(i*7)%23))::date,
      (ARRAY['New','Review','Approved','Enrolled','Rejected','Cancelled'])[1+(i-1)%6]);
    next_id := next_id+1;
  END LOOP;
END $$;
COMMIT;
