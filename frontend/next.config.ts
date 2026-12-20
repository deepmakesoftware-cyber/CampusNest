import type { NextConfig } from "next";

// Resolve once at build time. Only local development may use the loopback default.
const hosted = process.env.VERCEL === "1";
const configured = process.env.BACKEND_URL?.trim();
if (hosted && !configured) throw new Error("Set BACKEND_URL to your deployed API origin in Vercel.");

const backend = new URL(configured || "http://localhost:8080");
if (!["http:", "https:"].includes(backend.protocol) || backend.username || backend.password ||
    backend.pathname !== "/" || backend.search || backend.hash ||
    (hosted && (backend.protocol !== "https:" || ["localhost", "127.0.0.1", "[::1]"].includes(backend.hostname)))) {
  throw new Error("BACKEND_URL must be an API origin without credentials or paths. Use HTTPS on Vercel.");
}
const backendUrl = backend.origin;

const nextConfig: NextConfig = {
  /* config options here */
  cacheComponents: true,
  partialPrefetching: true,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
  // Forward every /api/* request to Spring Boot. The browser only ever talks to
  // this Next.js server (one origin), so session cookies work without CORS.
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendUrl}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
