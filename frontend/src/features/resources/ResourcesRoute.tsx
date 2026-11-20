import { Link, useLocation } from "react-router-dom";
import { AuthSessionService } from "../../services/AuthSessionService";
import { ApiNetworkError } from "../../services/HttpClient";
import styles from "../../RouteNotice.module.css";
import { ResourcesPage } from "./ResourcesPage.view";
import { getResourceTab } from "./resourceNavigation";
import { useResourceQuery } from "./useResourceQuery";

const auth = new AuthSessionService();

async function loadSession() {
  try {
    return await auth.getSession();
  } catch (error) {
    if (
      error instanceof ApiNetworkError &&
      [401, 403].includes(error.statusCode)
    )
      return null;
    throw error;
  }
}

function SignedInResources({ search }: { readonly search: string }) {
  const { state } = useResourceQuery(loadSession);
  if (state.status === "ready" && state.data)
    return <ResourcesPage key={getResourceTab(search)} />;

  return (
    <main className={styles.notice}>
      <h1>Resources</h1>
      {state.status === "loading" ? (
        <p role="status">Loading your workspace…</p>
      ) : state.status === "error" ? (
        <p role="status">No resources to show right now.</p>
      ) : (
        <p>
          <Link to="/login" state={{ next: `/resources${search}` }}>
            Log in to see your resources
          </Link>
        </p>
      )}
    </main>
  );
}

export function ResourcesRoute() {
  const { search } = useLocation();
  if (
    process.env.NODE_ENV === "development" &&
    new URLSearchParams(search).get("preview") === "1"
  ) {
    return <ResourcesPage key={getResourceTab(search)} />;
  }
  return <SignedInResources search={search} />;
}
