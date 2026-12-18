-- Run on a Neon development branch with Flyway migration V40 applied.
-- Reruns skip existing seed rows, preserving edits made through the app.
DO $seed$
DECLARE
    account_email CONSTANT text := 'eyadamr1644@gmail.com';
    account_id uuid;
    networks_id uuid;
    design_id uuid;
    network_project_id uuid;
    design_project_id uuid;
    personal_project_id uuid;
BEGIN
    SELECT id INTO account_id
    FROM app_user
    WHERE canonical_email = lower(account_email);

    IF account_id IS NULL THEN
        RAISE EXCEPTION 'No Rafiq account found for % on this database branch.', account_email;
    END IF;

    networks_id := md5('rafiq-project-demo-v1:networks:' || account_id::text)::uuid;
    design_id := md5('rafiq-project-demo-v1:design:' || account_id::text)::uuid;
    network_project_id := md5('rafiq-project-demo-v1:network-project:' || account_id::text)::uuid;
    design_project_id := md5('rafiq-project-demo-v1:design-project:' || account_id::text)::uuid;
    personal_project_id := md5('rafiq-project-demo-v1:personal-project:' || account_id::text)::uuid;

    INSERT INTO course (id, code, name, description, status)
    VALUES
        (networks_id, 'DEMO-NET', '[Demo] Computer Networks', 'Projects demo class.', 'active'),
        (design_id, 'DEMO-UX', '[Demo] Interface Design', 'Projects demo class.', 'active')
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO student_course (user_id, course_id, class_role, group_number)
    VALUES (account_id, networks_id, 'STUDENT', 1), (account_id, design_id, 'STUDENT', 2)
    ON CONFLICT (user_id, course_id) DO NOTHING;

    INSERT INTO project (id, title, description, course_id, status, due_date, created_by)
    VALUES
        (network_project_id, '[Demo] Campus network simulation',
         'Design the campus network and write up the simulation results.',
         networks_id, 'ACTIVE', now() + interval '10 days', account_id),
        (design_project_id, '[Demo] Study dashboard design',
         'Review the dashboard prototype and share the final design.',
         design_id, 'COMPLETED', now() + interval '21 days', account_id),
        (personal_project_id, '[Demo] Portfolio refresh',
         'Update the portfolio and publish two case studies.',
         NULL, 'ACTIVE', NULL, account_id)
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO project_member (project_id, user_id, role, status, joined_at)
    SELECT project_id, account_id, 'OWNER', 'ACCEPTED', now()
    FROM unnest(ARRAY[network_project_id, design_project_id, personal_project_id]) AS ids(project_id)
    ON CONFLICT (project_id, user_id) DO NOTHING;

    INSERT INTO project_task (id, project_id, title, description, status, assignee_id, due_date, created_by)
    SELECT md5(project_id::text || ':task:' || title)::uuid,
           project_id, title, description, status,
           CASE WHEN assigned THEN account_id END, due_date, account_id
    FROM (VALUES
        (network_project_id, 'Draw the topology', 'Map the three campus subnets.', 'DONE', true, now() - interval '3 days'),
        (network_project_id, 'Configure routers', 'Set up routing between subnets.', 'DOING', true, now() - interval '1 day'),
        (network_project_id, 'Review packet captures', 'Check the captured traffic.', 'REVIEW', true, now() + interval '3 days'),
        (network_project_id, 'Write the report', 'Summarize the results.', 'TODO', false, now() + interval '7 days'),
        (design_project_id, 'Review prototype', 'Check the cards and empty states.', 'DONE', true, now() - interval '2 days'),
        (design_project_id, 'Share final designs', 'Publish the reviewed design.', 'DONE', true, NULL),
        (personal_project_id, 'Choose case studies', 'Pick two recent projects.', 'TODO', true, NULL)
    ) AS seed_tasks(project_id, title, description, status, assigned, due_date)
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO project_doc (id, project_id, title, doc_type, tag, external_url, uploaded_by)
    SELECT md5(project_id::text || ':doc:' || title)::uuid,
           project_id, title, 'LINK', tag, 'https://example.org/', account_id
    FROM (VALUES
        (network_project_id, 'Simulation guidelines', 'GUIDELINE'),
        (network_project_id, 'Report reference', 'REPORT'),
        (network_project_id, 'Network presentation', 'SLIDES'),
        (design_project_id, 'Design handoff', 'DESIGN'),
        (personal_project_id, 'Portfolio reference', 'OTHER')
    ) AS seed_docs(project_id, title, tag)
    ON CONFLICT (id) DO NOTHING;
END;
$seed$;

-- Verify the projects visible to the account and their expected card counts.
SELECT p.title, c.code AS course_code, p.status, p.due_date,
       count(DISTINCT t.id) AS total_tasks,
       count(DISTINCT t.id) FILTER (WHERE t.status = 'DONE') AS done_tasks,
       count(DISTINCT d.id) AS doc_count
FROM project p
JOIN project_member pm ON pm.project_id = p.id AND pm.status = 'ACCEPTED'
JOIN app_user u ON u.id = pm.user_id
LEFT JOIN course c ON c.id = p.course_id
LEFT JOIN project_task t ON t.project_id = p.id
LEFT JOIN project_doc d ON d.project_id = p.id
WHERE u.canonical_email = 'eyadamr1644@gmail.com' AND p.title LIKE '[Demo]%'
GROUP BY p.id, c.code
ORDER BY p.title;
