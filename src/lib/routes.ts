export type RouteKey = "home" | "technical" | "promise" | "privacy";

export type Route = {
  key: RouteKey;
  path: string;
  label: string;
  title: string;
  description: string;
};

export const routes: Route[] = [
  {
    key: "home",
    path: "/",
    label: "Home",
    title: "FaceKey: sign in with your face when your fingers can’t",
    description:
      "FaceKey is a passkey provider for Android that unlocks your passkeys with a face scan, on your phone.",
  },
  {
    key: "technical",
    path: "/technical/",
    label: "Technical details",
    title: "Technical details · FaceKey",
    description:
      "How FaceKey works: requirements, passkeys, the face scan, what is stored on the phone, network connections, open components and known limits.",
  },
  {
    key: "promise",
    path: "/promise/",
    label: "Our promise",
    title: "Our promise · FaceKey",
    description: "What FaceKey promises about your face and your passkeys, and what it doesn’t promise.",
  },
  {
    key: "privacy",
    path: "/privacy/",
    label: "Privacy policy",
    title: "Privacy policy · FaceKey",
    description:
      "Privacy policy for FaceKey (com.loopax.facekey), an Android app made by Loopax Technologies.",
  },
];

/** Finds the route for a URL path; "/privacy", "/privacy/" and "/privacy/index.html" all match. */
export function findRoute(pathname: string): Route {
  let p = pathname.replace(/index\.html$/, "");
  if (!p.endsWith("/")) p += "/";
  return routes.find((r) => r.path === p) ?? routes[0];
}
