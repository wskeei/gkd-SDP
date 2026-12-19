const repository = process.env.GITHUB_REPOSITORY || "wskeei/SwipeGap";
const [owner, name] = repository.split("/");
const defaultBase = name.toLowerCase() === owner.toLowerCase() + ".github.io" ? "" : "/" + name;
const site = "https://" + owner.toLowerCase() + ".github.io" + (process.env.NEXT_PUBLIC_BASE_PATH ?? defaultBase);

export const locales = { "zh-CN": site + "/", en: site + "/en/" };
export const languages = { ...locales, "x-default": locales["zh-CN"] };
export const repo = "https://github.com/wskeei/SwipeGap";
export const download = repo + "/releases/latest";
export const license = repo + "/blob/main/LICENSE";
const shareImage = site + "/share.png";

export function siteMetadata(copy) {
  const { lang, metaTitle: title, intro: description, shareAlt: alt } = copy;
  const english = lang === "en";
  const url = locales[lang];
  return {
    title,
    description,
    alternates: { canonical: url, languages },
    openGraph: {
      type: "website",
      siteName: "SwipeGap",
      locale: english ? "en_US" : "zh_CN",
      alternateLocale: english ? "zh_CN" : "en_US",
      url,
      title,
      description,
      images: [{ url: shareImage, width: 1200, height: 630, alt }],
    },
    twitter: {
      card: "summary_large_image",
      title,
      description,
      images: [{ url: shareImage, alt }],
    },
  };
}

export function softwareApplication(copy) {
  return {
    "@context": "https://schema.org",
    "@type": "SoftwareApplication",
    "@id": locales["zh-CN"] + "#app",
    name: "SwipeGap",
    url: locales[copy.lang],
    description: copy.intro,
    applicationCategory: "UtilitiesApplication",
    operatingSystem: "Android 8.0 or later",
    featureList: copy.examples.map(([feature]) => feature),
    offers: { "@type": "Offer", price: 0, url: download },
    license,
    sameAs: repo,
  };
}
