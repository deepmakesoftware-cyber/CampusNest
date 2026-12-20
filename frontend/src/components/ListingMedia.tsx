"use client";

import { useState } from "react";
import type { ImageView } from "@/lib/types";

type PhotoProps = {
  src?: string | null;
  alt?: string;
  className?: string;
  priority?: boolean;
};

export function ListingPhoto({ src, alt = "", className = "", priority = false }: PhotoProps) {
  const [failed, setFailed] = useState<string | null>(null);
  return (
    <span className={"listing-photo " + className}>
      {src && failed !== src ? (
        // Private images must use the viewer’s session cookie.
        // eslint-disable-next-line @next/next/no-img-element
        <img src={src} alt={alt} className="h-full w-full object-cover"
          loading={priority ? "eager" : "lazy"} decoding="async" onError={() => setFailed(src)} />
      ) : (
        <span className="photo-missing" role="img" aria-label="Photo unavailable">
          <svg width="36" height="36" viewBox="0 0 32 32" fill="none" stroke="currentColor"
            strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d="M4 15 16 5l12 10M7 14v12h18V14M11 22v-6m0 4h10v2m-10-5h4v3" />
          </svg>
          <span>Photo unavailable</span>
        </span>
      )}
    </span>
  );
}

export function ListingGallery({ images, title }: { images: ImageView[]; title: string }) {
  const photos = images.flatMap((image) => [image.url, ...(image.samplePhotos ?? [])]);
  const [picked, setPicked] = useState<string | null>(null);
  const index = Math.max(0, picked ? photos.indexOf(picked) : 0);
  const move = (delta: number) => setPicked(photos[(index + delta + photos.length) % photos.length]);
  return (
    <section aria-label="Listing photos" aria-roledescription="carousel" className="gallery min-w-0">
      <div className="relative">
        <ListingPhoto src={photos[index]} alt={title + " · Photo " + (index + 1)} priority />
        {photos.length > 1 && (
          <>
            {[-1, 1].map((delta) => (
              <button type="button" key={delta} className={"gallery-step " + (delta < 0 ? "left-3" : "right-3")}
                onClick={() => move(delta)} aria-label={delta < 0 ? "Previous photo" : "Next photo"}>
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"
                  strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                  <path d={delta < 0 ? "m15 6-6 6 6 6" : "m9 6 6 6-6 6"} />
                </svg>
              </button>
            ))}
            <span aria-live="polite" className="absolute right-3 bottom-3 rounded-full bg-black/75 px-3 py-1 text-xs font-semibold text-white">
              {index + 1} / {photos.length}
            </span>
          </>
        )}
      </div>
      {photos.length > 1 && (
        <div className="mt-2 flex flex-wrap gap-2">
          {photos.map((url, i) => (
            <button type="button" key={url} aria-pressed={i === index} onClick={() => setPicked(url)}
              className="gallery-thumb" aria-label={"Show photo " + (i + 1)}>
              <ListingPhoto src={url} />
            </button>
          ))}
        </div>
      )}
    </section>
  );
}
