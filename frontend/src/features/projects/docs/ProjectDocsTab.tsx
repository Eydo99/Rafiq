export interface ProjectDocsTabProps {
  readonly projectId: string;
}

export function ProjectDocsTab({ projectId }: ProjectDocsTabProps) {
  return (
    <section aria-label="Project documents">
      <h2>Docs</h2>
      <p>Documents and links for project {projectId} will be rendered here.</p>
    </section>
  );
}
