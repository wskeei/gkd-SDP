const repository = process.env.GITHUB_REPOSITORY || "wskeei/SwipeGap";
const [owner, name] = repository.split("/");
const defaultBase = name.toLowerCase() === owner.toLowerCase() + ".github.io" ? "" : "/" + name;
const site = "https://" + owner.toLowerCase() + ".github.io" + (process.env.NEXT_PUBLIC_BASE_PATH ?? defaultBase);
const locales = { "zh-CN": site + "/", en: site + "/en/" };

export function siteMetadata(lang, title, description) {
  return {
    title,
    description,
    alternates: {
      canonical: locales[lang],
      languages: { ...locales, "x-default": locales["zh-CN"] },
    },
  };
}
