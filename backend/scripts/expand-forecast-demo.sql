-- Explicit educational dataset: fictional names, reserved invalid email domains.
-- Existing non-demo records are preserved. Repeatable top-up to 500 parents / 1500 applications.
BEGIN;
LOCK TABLE public.parents, public.enrollments IN EXCLUSIVE MODE;
DO $$
DECLARE
 surnames text[] := ARRAY['Иванов','Петров','Смирнов','Кузнецов','Попов','Волков','Соколов','Морозов','Новиков','Фёдоров','Орлов','Макаров','Зайцев','Белов','Соловьёв','Васильев','Павлов','Семёнов','Голубев','Виноградов','Богданов','Воробьёв','Тихонов','Ковалёв','Медведев'];
 names text[] := ARRAY['Александр','Дмитрий','Михаил','Иван','Андрей','Сергей','Алексей','Артём','Максим','Николай','Павел','Роман','Владимир','Виктор','Денис','Евгений','Константин','Олег','Илья','Антон'];
 patronymics text[] := ARRAY['Александрович','Дмитриевич','Михайлович','Иванович','Андреевич','Сергеевич','Алексеевич','Николаевич'];
 children text[] := ARRAY['Матвей','Марк','Лев','Тимофей','Даниил','Егор','Кирилл','Арсений','Фёдор','Мирон','Артём','Илья'];
 season int[] := ARRAY[7,8,10,12,14,11,9,16,18,13,9,8];
 ids int[]; pid int; eid int; missing int; n int:=0; slots int[]:='{}'; month_index int;
BEGIN
 SELECT coalesce(max(id),0)+1 INTO pid FROM public.parents;
 SELECT greatest(0,500-count(*)) INTO missing FROM public.parents;
 FOR i IN 1..missing LOOP
  INSERT INTO public.parents VALUES(pid,'Учебная запись','forecast-demo-'||pid||'@example.invalid','DEMO-'||pid);
  pid:=pid+1;
 END LOOP;
 FOR pid IN SELECT id FROM public.parents WHERE email LIKE 'forecast-demo-%@example.invalid' ORDER BY id LOOP
  UPDATE public.parents SET name=surnames[1+(n%25)]||' '||names[1+((n/25)%20)]||' '||patronymics[1+(n%8)] WHERE id=pid;
  n:=n+1;
 END LOOP;
 UPDATE public.enrollments e SET child_name=split_part(p.name,' ',1)||' '||children[1+(e.id%12)]
 FROM public.parents p WHERE p.id=e.parent_id AND p.email LIKE 'forecast-demo-%@example.invalid' AND e.child_name LIKE 'Демо ребёнок %';
 SELECT array_agg(id ORDER BY id) INTO ids FROM public.parents WHERE email LIKE 'forecast-demo-%@example.invalid';
 -- Repeated seasonal weights with a gradual annual increase, January 2023 to October 2026.
 FOR m IN 0..45 LOOP
  FOR k IN 1..(season[1+(m%12)]+m/12*2) LOOP slots:=array_append(slots,m); END LOOP;
 END LOOP;
 SELECT greatest(0,1500-count(*)) INTO missing FROM public.enrollments;
 SELECT coalesce(max(id),0)+1 INTO eid FROM public.enrollments;
 FOR i IN 1..missing LOOP
  month_index:=slots[1+floor((i-1)::numeric*array_length(slots,1)/greatest(1,missing))::int];
  pid:=ids[1+((i-1)%array_length(ids,1))];
  INSERT INTO public.enrollments(id,child_name,parent_id,created_at,status)
  SELECT eid,split_part(name,' ',1)||' '||children[1+(i%12)],pid,
    (date '2023-01-01'+make_interval(months=>month_index,days=>1+((i*7)%26)))::date,
    (ARRAY['New','Review','Approved','Enrolled','Enrolled','Cancelled'])[1+(i%6)]
  FROM public.parents WHERE id=pid;
  eid:=eid+1;
 END LOOP;
END $$;
COMMIT;
