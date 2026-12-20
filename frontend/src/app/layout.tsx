import type { Metadata, Viewport } from "next";
import { name, tagline } from "@/lib/brand";
import { DM_Sans } from "next/font/google";
import { Suspense } from "react";
import { CompareBar } from "@/components/CompareControls";
import SiteHeader from "@/components/SiteHeader";
import { AuthProvider } from "@/lib/auth";
import "./globals.css";

const dmSans = DM_Sans({
  variable: "--font-dm-sans",
  subsets: ["latin"],
});

const productionHost = process.env.VERCEL_PROJECT_PRODUCTION_URL || process.env.VERCEL_URL;
const site = process.env.NEXT_PUBLIC_APP_URL || (productionHost && "https://" + productionHost);
const metadataBase = site ? new URL(site) : undefined;
if (metadataBase && (metadataBase.username || metadataBase.password || metadataBase.pathname !== "/" ||
    metadataBase.search || metadataBase.hash || !["https:", "http:"].includes(metadataBase.protocol) ||
    (process.env.VERCEL === "1" && metadataBase.protocol !== "https:"))) {
  throw new Error("NEXT_PUBLIC_APP_URL must be the website origin. Use HTTPS on Vercel.");
}

export const viewport: Viewport = { themeColor: "#1b4332" };

export const metadata: Metadata = {
  metadataBase,
  applicationName: name,
  title: { default: name, template: "%s · " + name },
  description: tagline,
  openGraph: {
    type: "website",
    locale: "en_IN",
    siteName: name,
    title: name,
    description: tagline,
    images: metadataBase ? [{ url: "/share.png", width: 1200, height: 630, alt: name }] : undefined,
  },
  twitter: { card: "summary_large_image", title: name, description: tagline },
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="en"
      className={`${dmSans.variable} h-full antialiased`}
    >
      <body className="min-h-full flex flex-col">
        <AuthProvider>
          <SiteHeader />
          <div className="flex flex-1 flex-col">{children}</div>
          {/* reads the current URL, which Cache Components requires inside <Suspense> */}
          <Suspense fallback={null}>
            <CompareBar />
          </Suspense>
        </AuthProvider>
      </body>
    </html>
  );
}
