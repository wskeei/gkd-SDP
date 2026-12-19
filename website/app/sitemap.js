import { languages, locales } from "./site-metadata";
import { guideLanguages, guideLocales } from "./start-metadata";

export const dynamic = "force-static";

export default function sitemap() {
  return [
    ...Object.values(locales).map((url) => ({ url, alternates: { languages } })),
    ...Object.values(guideLocales).map((url) => ({ url, alternates: { languages: guideLanguages } })),
  ];
}
