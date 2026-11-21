import type { ReactElement } from "react";
import { render as renderView } from "@testing-library/react";
import { BrowserRouter } from "react-router-dom";

export function renderWithRouter(view: ReactElement) {
  return renderView(view, {
    wrapper: ({ children }) => (
      <BrowserRouter
        future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
      >
        {children}
      </BrowserRouter>
    ),
  });
}
