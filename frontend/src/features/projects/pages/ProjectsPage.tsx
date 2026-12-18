import styles from "./ProjectsPage.module.css";

export function ProjectsPage() {
  return (
    <main className={styles.page}>
      <header className={styles.header}>
        <h1 className={styles.title}>Projects</h1>
        <p className={styles.subtitle}>
          Manage your team projects, pending invitations, tasks, and documents.
        </p>
      </header>

      <section className={styles.placeholderCard}>
        <h2 className={styles.cardTitle}>Projects &amp; Invitations</h2>
        <p className={styles.cardText}>
          Your projects list and pending team invitations will appear here.
        </p>
      </section>
    </main>
  );
}
