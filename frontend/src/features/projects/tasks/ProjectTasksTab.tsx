export interface ProjectTasksTabProps {
  readonly projectId: string;
}

export function ProjectTasksTab({ projectId }: ProjectTasksTabProps) {
  return (
    <section aria-label="Project tasks">
      <h2>Tasks</h2>
      <p>Task board for project {projectId} will be rendered here.</p>
    </section>
  );
}
