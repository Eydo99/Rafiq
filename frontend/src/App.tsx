import React, { useEffect, useState } from "react";
import { StudentAppBar } from "./components/layout/StudentAppBar";
import styles from "./components/layout/StudentAppBar/StudentAppBar.module.css";
import { AppConfigProvider } from "./controllers/AppConfigContext";
import { LandingPage } from "./features/landing";
import { ResourcesPage } from "./features/resources";

function App() {
  const [dark, setDark] = useState(() => {
    try {
      return window.localStorage.getItem("rafiq-theme") === "night";
    } catch {
      return false;
    }
  });

  useEffect(() => {
    try {
      window.localStorage.setItem("rafiq-theme", dark ? "night" : "day");
    } catch {
      // The current session still works if storage is blocked.
    }
  }, [dark]);

  const isResourcesRoute =
    typeof window !== "undefined" &&
    window.location.pathname.startsWith("/resources");

  if (isResourcesRoute) {
    return (
      <div className={styles.shell} data-theme={dark ? "night" : "day"}>
        <StudentAppBar
          dark={dark}
          onToggleTheme={() => setDark((current) => !current)}
        />
        <ResourcesPage />
      </div>
    );
  }

  return (
    <AppConfigProvider>
      <LandingPage />
    </AppConfigProvider>
  );
}

export default App;
