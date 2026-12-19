import { languages, locales } from "./site-metadata";

export const dynamic = "force-static";

export default function sitemap() {
  return Object.values(locales).map((url) => ({
    url,
    alternates: { languages },
  }));
}
