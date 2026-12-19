import { locales, siteMetadata } from "./site-metadata";
export const guideLocales = Object.fromEntries(
  Object.entries(locales).map(([lang, base]) => [lang, base + "start/"]),
);
export const guideLanguages = { ...guideLocales, "x-default": guideLocales["zh-CN"] };
export function guideMetadata(copy) {
  const base = siteMetadata(copy);
  const url = guideLocales[copy.lang];
  return { ...base, alternates: { canonical: url, languages: guideLanguages }, openGraph: { ...base.openGraph, url } };
}
