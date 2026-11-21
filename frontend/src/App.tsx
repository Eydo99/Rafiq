import { BrowserRouter, Route, Routes } from "react-router-dom";
import { KhayamiyaCanvas } from "./components/layout/KhayamiyaCanvas";
import { OuterLatticeFrame } from "./components/layout/OuterLatticeFrame";
import { AppConfigProvider } from "./controllers/AppConfigContext";
import { useLandingController } from "./controllers/useLandingController";
import { LandingPage } from "./features/landing";
import { NavbarSection } from "./features/landing/sections/Navbar";
import { WorkspaceGate } from "./features/auth/WorkspaceGate";
import { useBrowserSession } from "./features/auth/useBrowserSession";
import noticeStyles from "./RouteNotice.module.css";
import { LoginPage } from "./features/auth/LoginPage.view";
import { ChatPage } from "./features/chat";
import { ResourcesRoute } from "./features/resources/ResourcesRoute";
import { RouteNotice } from "./RouteNotice";
import { appPaths, workspacePages } from "./routing/appPaths";
import { RouteScroll } from "./routing/RouteScroll";

function AppRoutes() {
  const landing = useLandingController();
  const { status, refreshSession } = useBrowserSession();

  return (
    <OuterLatticeFrame
      isDark={landing.isDark}
      isSwitching={landing.isSwitchingTheme}
    >
      <KhayamiyaCanvas>
        <NavbarSection
          navLinks={landing.model.navLinks}
          signedIn={status === "signed-in"}
          locale={landing.locale}
          navActions={landing.model.navActions}
          isDark={landing.isDark}
          onToggleTheme={landing.toggleTheme}
          onToggleLocale={landing.toggleLocale}
        />
        <RouteScroll />
        <Routes>
          <Route
            path={appPaths.home}
            element={<LandingPage landing={landing} />}
          />
          <Route
            path={appPaths.resources}
            element={<ResourcesRoute status={status} locale={landing.locale} />}
          />
          {workspacePages.map((page) => (
            <Route
              key={page.path}
              path={page.path}
              element={
                <WorkspaceGate
                  status={status}
                  locale={landing.locale}
                  title={page[landing.locale]}
                >
                  {page.path === appPaths.chat ? (
                    <ChatPage />
                  ) : (
                    <main className={noticeStyles.notice}>
                      <h1>{page[landing.locale]}</h1>
                    </main>
                  )}
                </WorkspaceGate>
              }
            />
          ))}
          <Route
            path={appPaths.login}
            element={
              <LoginPage locale={landing.locale} onSignedIn={refreshSession} />
            }
          />
          <Route
            path={appPaths.signup}
            element={
              <RouteNotice path={appPaths.signup} locale={landing.locale} />
            }
          />
          <Route
            path="*"
            element={<RouteNotice path="*" locale={landing.locale} />}
          />
        </Routes>
      </KhayamiyaCanvas>
    </OuterLatticeFrame>
  );
}

export default function App() {
  return (
    <BrowserRouter
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <AppConfigProvider>
        <AppRoutes />
      </AppConfigProvider>
    </BrowserRouter>
  );
}
