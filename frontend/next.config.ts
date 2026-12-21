import type { NextConfig } from "next";

// Where the Spring Boot API runs. Set BACKEND_URL in frontend/.env.local to change it.
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  /* config options here */
  cacheComponents: true,
  // Hide the idle dev badge (it covered header buttons in demos); errors still show.
  devIndicators: false,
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
      // B1: Google sign-in goes through Spring Security; Google sends the browser back to this site.
      {
        source: "/oauth2/:path*",
        destination: `${backendUrl}/oauth2/:path*`,
      },
      {
        source: "/login/oauth2/:path*",
        destination: `${backendUrl}/login/oauth2/:path*`,
      },
    ];
  },
};

export default nextConfig;
