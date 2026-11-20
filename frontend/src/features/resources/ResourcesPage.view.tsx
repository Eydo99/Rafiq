import { FormEvent, useRef, useState } from "react";
import type {
  EnrolledCourseDto,
  ResourceKind,
  ResourceSearchFilters,
} from "../../models/interfaces/resources.dto";
import { ResourcesApiService } from "../../services/ResourcesApiService";
import { ResourceSearch } from "./ResourceSearch.view";
import {
  getResourceTab,
  resourceHref,
  resourceTabs,
} from "./resourceNavigation";
import { ResourceOverview } from "./sections/Overview/ResourceOverview.view";
import styles from "./ResourcesPage.module.css";

const defaultService = new ResourcesApiService();

export function ResourcesPage({
  service = defaultService,
}: {
  service?: ResourcesApiService;
}) {
  const tab = getResourceTab();
  const filterMenu = useRef<HTMLDetailsElement>(null);
  const [input, setInput] = useState("");
  const [kind, setKind] = useState<ResourceKind | "">("");
  const [courseId, setCourseId] = useState("");
  const [courses, setCourses] = useState<ReadonlyArray<EnrolledCourseDto>>();
  const [loadingCourses, setLoadingCourses] = useState(false);

  async function loadCourses() {
    setLoadingCourses(true);
    try {
      const response = await service.getEnrolledCourses();
      setCourses(response.items);
    } catch {
      // Leave the list empty and retry the next time Filters opens.
    } finally {
      setLoadingCourses(false);
    }
  }
  const [filters, setFilters] = useState<ResourceSearchFilters>();

  function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (filterMenu.current) filterMenu.current.open = false;
    const query = input.trim();
    setFilters(
      query || kind || courseId ? { query, kind, courseId } : undefined,
    );
  }

  return (
    <main className={styles.workspace} aria-label="Resources">
      <div className={styles.topPanel}>
        <nav className={styles.tabs} aria-label="Resource sections">
          {resourceTabs.map(({ id, label }) => (
            <a
              key={id}
              href={resourceHref(id)}
              aria-current={id === tab ? "page" : undefined}
            >
              {label}
            </a>
          ))}
        </nav>

        <form className={styles.search} role="search" onSubmit={search}>
          <input
            aria-label="Search resources"
            placeholder="Search resources"
            type="search"
            value={input}
            onChange={(event) => setInput(event.target.value)}
          />
          <button type="submit">Search</button>
          <details
            className={styles.filters}
            ref={filterMenu}
            onToggle={(event) => {
              if (event.currentTarget.open && !courses && !loadingCourses) {
                void loadCourses();
              }
            }}
            onKeyDown={(event) => {
              if (event.key === "Escape" && event.currentTarget.open) {
                event.currentTarget.open = false;
                event.currentTarget.querySelector("summary")?.focus();
              }
            }}
          >
            <summary>
              <svg
                aria-hidden="true"
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <path d="M3 5h18l-7 8v5l-4 2v-7z" />
              </svg>
              Filters
              {kind || courseId
                ? ` (${Number(Boolean(kind)) + Number(Boolean(courseId))})`
                : ""}
            </summary>
            <div className={styles.filterPanel}>
              <label>
                Resource type
                <select
                  value={kind}
                  onChange={(event) =>
                    setKind(event.target.value as ResourceKind | "")
                  }
                >
                  <option value="">All types</option>
                  <option value="sheet">Sheets</option>
                  <option value="lab">Labs</option>
                  <option value="lecture">Lectures</option>
                  <option value="reference">References</option>
                  <option value="exam">Exams</option>
                  <option value="past-paper">Past papers</option>
                </select>
              </label>
              <label>
                Course
                <select
                  value={courseId}
                  disabled={!courses?.length}
                  onChange={(event) => setCourseId(event.target.value)}
                >
                  <option value="">
                    {loadingCourses
                      ? "Loading courses…"
                      : courses?.length
                        ? "All enrolled courses"
                        : "No enrolled courses to show"}
                  </option>
                  {courses?.map(({ id, name }) => (
                    <option key={id} value={id}>
                      {name}
                    </option>
                  ))}
                </select>
              </label>
              <button type="submit">Apply filters</button>
            </div>
          </details>
        </form>
      </div>

      <div className={styles.content}>
        {filters ? (
          <ResourceSearch
            key={JSON.stringify(filters)}
            filters={filters}
            service={service}
            onClear={() => {
              setInput("");
              setKind("");
              setCourseId("");
              setFilters(undefined);
            }}
          />
        ) : tab === "overview" ? (
          <ResourceOverview service={service} />
        ) : (
          <section className={styles.panel}>
            <h1>{resourceTabs.find(({ id }) => id === tab)?.label}</h1>
            <p>This section is not available yet.</p>
          </section>
        )}
      </div>
    </main>
  );
}
