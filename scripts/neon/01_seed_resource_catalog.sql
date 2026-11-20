-- Run after Flyway has applied V7 through V9. Use a Neon development branch.
begin;

create temporary table rafiq_seed_courses (
    code text primary key,
    name text not null,
    academic_level smallint not null,
    bylaws_year smallint,
    topics text[] not null
) on commit drop;

insert into rafiq_seed_courses values
    ('CSE321', 'Design and Analysis of Algorithms', 3, 2020,
     array['Asymptotic analysis', 'Divide and conquer', 'Dynamic programming', 'Greedy algorithms',
           'Graph traversal', 'Shortest paths']),
    ('CSE334', 'Computer Networks', 3, 2020,
     array['Network layering', 'IPv4 and subnetting', 'Routing', 'TCP and UDP',
           'Congestion control', 'DNS and HTTP']),
    ('CSE322', 'Software Engineering', 3, 2020,
     array['Requirements engineering', 'Use cases', 'Software architecture', 'Design patterns',
           'Testing strategies', 'Continuous integration']),
    ('CSE351', 'Introduction to AI', 3, 2020,
     array['State-space search', 'Heuristic search', 'Constraint satisfaction', 'Game trees',
           'Probabilistic reasoning', 'Introduction to machine learning']),
    ('CSE371', 'Database Systems', 3, 2020,
     array['Entity relationship modeling', 'Relational algebra', 'SQL joins', 'Normalization',
           'Indexes and query plans', 'Transactions and isolation']),
    ('BUS342', 'Entrepreneurship and Innovation', 3, 2020,
     array['Opportunity discovery', 'Customer interviews', 'Value propositions', 'Business models',
           'Financial projections', 'Pitch development']),
    ('CSE492', 'BlockChains', 4, null,
     array['Distributed ledgers', 'Cryptographic hashing', 'Consensus', 'Smart contracts',
           'Wallets and transactions', 'Layer-two protocols']),
    ('CSE421', 'Introduction to Compilers', 4, null,
     array['Lexical analysis', 'Context-free grammars', 'Parsing', 'Semantic analysis',
           'Intermediate representation', 'Code generation']);

insert into course (id, code, name, academic_level, bylaws_year)
select md5('rafiq-neon-demo:course:' || code)::uuid, code, name,
       academic_level, bylaws_year
from rafiq_seed_courses
on conflict (id) do update
set code = excluded.code, name = excluded.name,
    academic_level = excluded.academic_level, bylaws_year = excluded.bylaws_year;

create temporary table rafiq_seed_resources on commit drop as
with kinds(kind, label, quantity) as (
    values ('sheet', 'Sheet', 5), ('lab', 'Lab', 3), ('lecture', 'Lecture', 6),
           ('reference', 'Reference', 2), ('exam', 'Practice exam', 1),
           ('past-paper', 'Past paper', 2)
)
select
    md5('rafiq-neon-demo:resource:' || c.code || ':' || k.kind || ':' || n)::uuid as id,
    md5('rafiq-neon-demo:course:' || c.code)::uuid as course_id,
    k.kind,
    format('%s %s: %s', k.label, lpad(n::text, 2, '0'), c.topics[n]) as title,
    n as ordinal
from rafiq_seed_courses c
cross join kinds k
cross join lateral generate_series(1, k.quantity) as seq(n);

insert into resource (id, course_id, kind, title, resource_url, submission_url, created_at, updated_at)
select id, course_id, kind, title,
       'https://drive.google.com/file/d/1aVIwS3vHj7xUWxQlnsd2EZjftXJT5kwd/view',
       'https://docs.google.com/forms/d/e/1FAIpQLSffGkEvoa7luOWLXyqTQbixtAu-YfCGW-7Vgf0Vyt4hzMJB7A/viewform?usp=send_form',
       now() - ordinal * interval '1 day',
       case when ordinal % 3 = 0 then now() else now() - ordinal * interval '1 day' end
from rafiq_seed_resources
on conflict (id) do update
set title = excluded.title, resource_url = excluded.resource_url,
    submission_url = excluded.submission_url;

insert into resource_assignment (resource_id, due_at)
select id, now() + (ordinal + case when kind = 'lab' then 2 else 0 end) * interval '1 day'
from rafiq_seed_resources
where kind in ('sheet', 'lab')
on conflict (resource_id) do update set due_at = excluded.due_at;

select c.code, c.name, c.academic_level, c.bylaws_year, count(*) as seeded_resources
from rafiq_seed_resources r
join course c on c.id = r.course_id
group by c.code, c.name, c.academic_level, c.bylaws_year
order by c.academic_level, c.code;

commit;
