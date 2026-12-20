import type { MetadataRoute } from "next";
import { name, tagline } from "@/lib/brand";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name,
    short_name: name,
    description: tagline,
    start_url: "/",
    scope: "/",
    display: "standalone",
    background_color: "#faf9f6",
    theme_color: "#1b4332",
    icons: [192, 512].map((size) => ({
      src: "/campusnest-" + size + ".png",
      sizes: size + "x" + size,
      type: "image/png",
    })),
  };
}
