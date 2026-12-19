alter table course
    add column if not exists code varchar(16),
    add column if not exists academic_level smallint,
    add column if not exists bylaws_year smallint;

alter table student_course
    add column if not exists group_number smallint;

alter table resource
    add column if not exists submission_url varchar(2000);
