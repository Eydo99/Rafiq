import { BrowserRouter, Route, Routes } from "react-router-dom";
import { KhayamiyaCanvas } from "./components/layout/KhayamiyaCanvas";
import { OuterLatticeFrame } from "./components/layout/OuterLatticeFrame";
import { AppConfigProvider } from "./controllers/AppConfigContext";
import { useLandingController } from "./controllers/useLandingController";
import { LandingPage } from "./features/landing";
import { NavbarSection } from "./features/landing/sections/Navbar";
import { LoginPage } from "./features/auth/LoginPage.view";
import { ResourcesRoute } from "./features/resources/ResourcesRoute";
import { RouteNotice } from "./RouteNotice";
import { appPaths } from "./routing/appPaths";
import { RouteScroll } from "./routing/RouteScroll";

function AppRoutes() {
  const landing = useLandingController();

  return (
    <OuterLatticeFrame
      isDark={landing.isDark}
      isSwitching={landing.isSwitchingTheme}
    >
      <KhayamiyaCanvas>
        <NavbarSection
          navLinks={landing.model.navLinks}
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
          <Route path={appPaths.resources} element={<ResourcesRoute />} />
          <Route
            path={appPaths.login}
            element={<LoginPage locale={landing.locale} />}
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
