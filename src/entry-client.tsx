import { StrictMode } from "react";
import { hydrateRoot, createRoot } from "react-dom/client";
import { App } from "./App";
import { findRoute } from "./lib/routes";
import "./styles/site.css";

const route = findRoute(window.location.pathname);
if (!document.title) document.title = route.title;
const root = document.getElementById("root")!;
const app = (
  <StrictMode>
    <App route={route} />
  </StrictMode>
);

// Built pages arrive prerendered and are hydrated; the dev server starts empty.
if (root.firstElementChild) hydrateRoot(root, app);
else createRoot(root).render(app);
