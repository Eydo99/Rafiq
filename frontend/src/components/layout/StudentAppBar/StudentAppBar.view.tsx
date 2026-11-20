import styles from "./StudentAppBar.module.css";

const destinations = [
  ["Today", null],
  ["Planner", null],
  ["Resources", "/resources"],
  ["Chat", null],
  ["Notes", null],
] as const;

const moreItems = [
  "Projects",
  "Classes",
  "Courses & exams",
  "Community",
  "Settings",
];

interface Props {
  readonly dark: boolean;
  readonly onToggleTheme: () => void;
}

function BarIcon({
  name,
}: {
  readonly name: "calendar" | "moon" | "sun" | "chevron" | "account";
}) {
  const paths = {
    calendar:
      "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M7 3v4 M17 3v4 M3 10h18",
    moon: "M20 15.5A8.5 8.5 0 0 1 8.5 4 8.5 8.5 0 1 0 20 15.5Z",
    sun: "M12 2v2 M12 20v2 M2 12h2 M20 12h2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M4.9 19.1l1.4-1.4 M17.7 6.3l1.4-1.4 M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0",
    chevron: "m6 9 6 6 6-6",
    account:
      "M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0 M4 21v-2a4 4 0 0 1 4-4h8a4 4 0 0 1 4 4v2",
  };
  const size = name === "chevron" ? 14 : 20;

  return (
    <svg
      aria-hidden="true"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d={paths[name]} />
    </svg>
  );
}

export function StudentAppBar({ dark, onToggleTheme }: Props) {
  const preview =
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(window.location.search).get("preview") === "1";
  const logo = dark ? "rafiq-nav-dark-ltr.svg" : "rafiq-nav-light-ltr.svg";

  return (
    <header className={styles.bar}>
      <a className={styles.brand} href="/" aria-label="Rafiq home">
        <img
          src={`${process.env.PUBLIC_URL}/brand/${logo}`}
          alt="Rafiq"
          width="82"
          height="40"
        />
      </a>

      <nav className={styles.nav} aria-label="Student workspace">
        {destinations.map(([label, href]) =>
          href ? (
            <a
              key={label}
              href={
                label === "Resources" && preview ? "/resources?preview=1" : href
              }
              aria-current={label === "Resources" ? "page" : undefined}
            >
              {label}
            </a>
          ) : (
            <button key={label} type="button" disabled>
              {label}
            </button>
          ),
        )}
        <details className={styles.menu}>
          <summary>
            More <BarIcon name="chevron" />
          </summary>
          <ul className={styles.popover}>
            {moreItems.map((item) => (
              <li key={item}>{item}</li>
            ))}
          </ul>
        </details>
      </nav>

      <div className={styles.actions}>
        <button
          type="button"
          className={styles.language}
          aria-label="Language"
          disabled
        >
          EN <span aria-hidden="true" /> <bdi lang="ar">عربي</bdi>
        </button>
        <button
          type="button"
          className={styles.iconButton}
          aria-label="Notifications"
          disabled
        >
          <BarIcon name="calendar" />
        </button>
        <button
          type="button"
          className={styles.iconButton}
          aria-pressed={dark}
          aria-label="Toggle night mode"
          onClick={onToggleTheme}
        >
          <BarIcon name={dark ? "sun" : "moon"} />
        </button>
        <button
          type="button"
          className={styles.avatar}
          aria-label="Account"
          disabled
        >
          <BarIcon name="account" />
        </button>
      </div>
    </header>
  );
}
