import { BrowserRouter, Route, Routes, useLocation } from "react-router-dom";
import { WorkspaceCompanion } from "./components/characters/WorkspaceCompanion";
import { KhayamiyaCanvas } from "./components/layout/KhayamiyaCanvas";
import { OuterLatticeFrame } from "./components/layout/OuterLatticeFrame";
import { AppConfigProvider } from "./controllers/AppConfigContext";
import { useLandingController } from "./controllers/useLandingController";
import { LandingPage } from "./features/landing";
import { NavbarSection } from "./features/landing/sections/Navbar";
import { WorkspaceGate } from "./features/auth/WorkspaceGate";
import { useBrowserSession } from "./features/auth/useBrowserSession";
import noticeStyles from "./RouteNotice.module.css";
import { AuthExperience } from "./features/auth/AuthExperience";
import "./features/auth/auth-generated.css";
import { ChatPage } from "./features/chat";
import { DashboardPage } from "./features/dashboard";
import { PlannerPage } from "./features/planner";
import { AdminPage, AdminRoute } from "./features/admin";
import { ClassesPage, ClassesRoute, ClassWorkspace } from "./features/classes";
import { ProjectsPage, ProjectWorkspacePage } from "./features/projects";
import { useProjectInvitations } from "./features/projects/hooks/useProjectInvitations";
import { useProjectSocket } from "./features/projects/hooks/useProjectEvents";
import { ResourcesRoute } from "./features/resources/ResourcesRoute";
import { RouteNotice } from "./RouteNotice";
import { appPaths, workspacePages } from "./routing/appPaths";
import { RouteScroll } from "./routing/RouteScroll";

function AppRoutes() {
  const landing = useLandingController();
  const { status, account, refreshSession } = useBrowserSession();
  const location = useLocation();
  const signedInUserId = status === "signed-in" ? account?.userId : undefined;
  const projectSocketConnected = useProjectSocket(signedInUserId);
  const invitations = useProjectInvitations(
    signedInUserId,
    location.pathname.replace(/\/+$/, "") === appPaths.projects,
    projectSocketConnected,
  );
  const isAdmin = account?.roleCodes.includes("ADMIN") ?? false;
  const authPage =
    location.pathname === appPaths.login ||
    location.pathname === appPaths.signup ||
    location.pathname === "/login/mfa" ||
    location.pathname === "/login/mfa/enrollment" ||
    location.pathname.startsWith("/account/security");

  return (
    <OuterLatticeFrame
      isDark={landing.isDark}
      isSwitching={landing.isSwitchingTheme}
    >
      <KhayamiyaCanvas>
        {!authPage && (
          <NavbarSection
            navLinks={landing.model.navLinks}
            signedIn={status === "signed-in"}
            locale={landing.locale}
            navActions={landing.model.navActions}
            isDark={landing.isDark}
            pendingProjectInvitesCount={invitations.items.length}
            onToggleTheme={landing.toggleTheme}
            onToggleLocale={landing.toggleLocale}
          />
        )}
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
          <Route
            path={appPaths.planner}
            element={
              <WorkspaceGate
                status={status}
                locale={landing.locale}
                title={
                  landing.locale === "ar" ? "المخطط الذكي" : "Smart Planner"
                }
              >
                <PlannerPage isAdmin={isAdmin} />
              </WorkspaceGate>
            }
          />
          <Route
            path={appPaths.classes}
            element={
              <ClassesRoute status={status} locale={landing.locale}>
                <ClassesPage />
              </ClassesRoute>
            }
          />
          <Route
            path={`${appPaths.classes}/:courseId`}
            element={
              <ClassesRoute status={status} locale={landing.locale}>
                <ClassWorkspace />
              </ClassesRoute>
            }
          />
          <Route
            path={`${appPaths.projects}/:projectId`}
            element={
              <WorkspaceGate
                status={status}
                locale={landing.locale}
                title={landing.locale === "ar" ? "المشاريع" : "Projects"}
              >
                <ProjectWorkspacePage
                  locale={landing.locale}
                  userId={account?.userId}
                />
              </WorkspaceGate>
            }
          />
          {workspacePages
            .filter((page) => page.path !== appPaths.classes)
            .map((page) => (
              <Route
                key={page.path}
                path={page.path}
                element={
                  <WorkspaceGate
                    status={status}
                    locale={landing.locale}
                    title={page[landing.locale]}
                  >
                    {page.path === appPaths.dashboard ? (
                      <DashboardPage isAdmin={isAdmin} />
                    ) : page.path === appPaths.chat ? (
                      <ChatPage />
                    ) : page.path === appPaths.projects ? (
                      <ProjectsPage
                        locale={landing.locale}
                        invitations={invitations}
                      />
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
            path={appPaths.admin}
            element={
              <AdminRoute
                status={status}
                account={account}
                locale={landing.locale}
              >
                <AdminPage />
              </AdminRoute>
            }
          />
          <Route
            path={appPaths.login}
            element={
              <AuthExperience
                locale={landing.locale}
                account={account}
                sessionStatus={status}
                onSessionChange={refreshSession}
              />
            }
          />
          <Route
            path="/login/mfa"
            element={
              <AuthExperience
                locale={landing.locale}
                account={account}
                sessionStatus={status}
                onSessionChange={refreshSession}
              />
            }
          />
          <Route
            path="/login/mfa/enrollment"
            element={
              <AuthExperience
                locale={landing.locale}
                account={account}
                sessionStatus={status}
                onSessionChange={refreshSession}
              />
            }
          />
          <Route
            path="/account/security/*"
            element={
              <AuthExperience
                locale={landing.locale}
                account={account}
                sessionStatus={status}
                onSessionChange={refreshSession}
              />
            }
          />
          <Route
            path={appPaths.signup}
            element={
              <AuthExperience
                locale={landing.locale}
                account={account}
                sessionStatus={status}
                onSessionChange={refreshSession}
              />
            }
          />
          <Route
            path="*"
            element={<RouteNotice path="*" locale={landing.locale} />}
          />
        </Routes>
        <WorkspaceCompanion
          locale={landing.locale}
          username={account?.username}
          userId={account?.userId}
          signedIn={status === "signed-in"}
        />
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
