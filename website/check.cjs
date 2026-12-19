const assert = require("node:assert/strict");
const { chromium } = require("playwright-core");
const base = new URL(process.env.SITE_URL || "http://127.0.0.1:4173/");
const ids = ["hourglass", "phone", "ring", "barrier", "rhythm", "logo"];
const executablePath = process.env.CHROME_BIN;

const releaseUrl = "https://github.com/wskeei/SwipeGap/releases/latest";
const [owner, name] = (process.env.GITHUB_REPOSITORY || "wskeei/SwipeGap").split("/");
const host = owner.toLowerCase() + ".github.io";
const prefix = process.env.NEXT_PUBLIC_BASE_PATH ??
  (host === name.toLowerCase() ? "" : "/" + name);
const publicBase = new URL("https://" + host + prefix + "/");
const locales = { "zh-CN": publicBase.href, en: new URL("en/", publicBase).href };
const alternates = { ...locales, "x-default": locales["zh-CN"] };

function previewUrl(publicUrl) {
  assert.ok(publicUrl.startsWith(publicBase.href), "Outside the project: " + publicUrl);
  return new URL(publicUrl.slice(publicBase.href.length), base).href;
}

async function checkSeo(page, en, jsEnabled) {
  const canonical = locales[en ? "en" : "zh-CN"];
  assert.deepEqual(await page.locator('head link[rel="canonical"]').evaluateAll(ns =>
    ns.map(n => n.href)), [canonical]);
  const links = await page.locator('head link[rel="alternate"][hreflang]').evaluateAll(ns =>
    ns.map(n => [n.hreflang, n.href]));
  assert.equal(links.length, Object.keys(alternates).length);
  assert.deepEqual(Object.fromEntries(links), alternates);
  const meta = key => page.locator('head meta[name="' + key + '"], head meta[property="' + key + '"]').getAttribute("content");
  assert.equal(await meta("og:url"), canonical);
  assert.equal(await meta("og:title"), await page.title());
  assert.match(await page.title(), /SwipeGap/);
  assert.equal(await meta("og:locale"), en ? "en_US" : "zh_CN");
  assert.ok((await meta("description")).trim());
  assert.equal(await meta("og:description"), await meta("description"));
  assert.equal(await meta("twitter:card"), "summary_large_image");
  assert.ok((await meta("og:image:alt")).trim());
  const imageUrl = await meta("og:image");
  assert.equal(await meta("twitter:image"), imageUrl);
  const image = await page.request.get(previewUrl(imageUrl), { maxRedirects: 0 });
  assert.equal(image.status(), 200, "The share image must exist at the Pages path");
  assert.match(image.headers()["content-type"], /^image\/png(?:;|$)/);
  const png = await image.body();
  assert.equal(png.subarray(0, 8).toString("hex"), "89504e470d0a1a0a");
  assert.equal(png.readUInt32BE(16), Number(await meta("og:image:width")));
  assert.equal(png.readUInt32BE(20), Number(await meta("og:image:height")));

  const robots = await page.locator('head meta[name="robots"], head meta[name="googlebot"]').evaluateAll(ns =>
    ns.map(n => n.content).join(" "));
  assert.doesNotMatch(robots, /\b(?:noindex|nosnippet|none)\b/i);
  const source = await page.locator('script[type="application/ld+json"]').allTextContents();
  const apps = source.map(value => JSON.parse(value)).filter(schema => schema["@type"] === "SoftwareApplication");
  assert.equal(apps.length, 1);
  const app = apps[0];
  assert.equal(app["@context"], "https://schema.org");
  assert.equal(app.name, "SwipeGap");
  assert.equal(app.url, canonical);
  assert.equal(app.description, await meta("description"));
  assert.match(app.operatingSystem, /Android 8\.0/i);
  assert.equal(app.applicationCategory, "UtilitiesApplication");
  assert.ok(app.offers.price === 0 || app.offers.price === "0");
  assert.equal(app.offers.url, releaseUrl);
  assert.equal(app.license, "https://github.com/wskeei/SwipeGap/blob/main/LICENSE");
  assert.ok(!("aggregateRating" in app || "review" in app), "Do not invent reviews");
  assert.match(await page.locator("main").textContent(), en ? /Free download/i : /免费下载/);
  const headings = await page.locator("main h2").allTextContents();
  assert.ok(Array.isArray(app.featureList) && app.featureList.length &&
            app.featureList.every(feature => headings.includes(feature)),
            "Structured features should be visible in this locale");
  const guide = en ? "guide.en.md" : "guide.md";
  assert.ok(await page.locator('a[href*="/docs/' + guide + '"]').count(), "Localized guide missing");

  if (jsEnabled || !en) return;
  const sitemap = await page.request.get(new URL("sitemap.xml", base).href, { maxRedirects: 0 });
  assert.equal(sitemap.status(), 200);
  assert.match(sitemap.headers()["content-type"], /\bxml\b/);
  const entries = await page.evaluate(source => {
    const xml = new DOMParser().parseFromString(source, "application/xml");
    if (xml.querySelector("parsererror")) throw new Error("Malformed sitemap.xml");
    const ns = "http://www.sitemaps.org/schemas/sitemap/0.9";
    return [...xml.getElementsByTagNameNS(ns, "url")].map(node => ({
      url: node.getElementsByTagNameNS(ns, "loc")[0]?.textContent.trim(),
      links: [...node.getElementsByTagNameNS("http://www.w3.org/1999/xhtml", "link")]
        .map(link => [link.getAttribute("hreflang"), link.getAttribute("href")]),
    }));
  }, await sitemap.text());
  assert.deepEqual(entries.map(entry => entry.url).sort(), Object.values(locales).sort());
  for (const entry of entries) {
    assert.equal(entry.links.length, Object.keys(alternates).length);
    assert.deepEqual(Object.fromEntries(entry.links), alternates);
    const response = await page.request.get(previewUrl(entry.url), { maxRedirects: 0 });
    assert.equal(response.status(), 200, "Non-indexable sitemap entry: " + entry.url);
    assert.match(response.headers()["content-type"], /^text\/html(?:;|$)/);
  }
}



async function check(browser, { locale, mobile, javaScriptEnabled = true }) {
  const context = await browser.newContext({
    javaScriptEnabled,
    locale: javaScriptEnabled ? locale : locale === "en-US" ? "zh-CN" : "en-US",
    viewport: mobile ? { width: 390, height: 844 } : { width: 1440, height: 900 },
    reducedMotion: mobile ? "reduce" : "no-preference",
  });
  try {
    const page = await context.newPage();
    page.setDefaultTimeout(8000);
    const problems = [];
    page.on("pageerror", e => problems.push(e.message));
    page.on("response", r => {
      if (new URL(r.url()).origin === base.origin && r.status() >= 400)
        problems.push(`${r.status()} ${r.url()}`);
    });
    const en = locale === "en-US";
    const url = new URL(en ? "en/" : "./", base);
    const response = await page.goto(url.href);
    assert.equal(response.status(), 200);
    assert.equal(page.url(), url.href);
    assert.equal(response.request().redirectedFrom(), null, "Locale URLs must not redirect");
    await checkSeo(page, en, javaScriptEnabled);
    assert.match(await page.locator("html").getAttribute("lang"), en ? /^en/i : /^zh/i);
    await page.locator("h1").waitFor();
    assert.deepEqual(await page.locator("[data-story-step]").evaluateAll(ns =>
      ns.map(n => n.dataset.storyStep)), ids);
    const downloads = page.locator('a[href="https://github.com/wskeei/SwipeGap/releases/latest"]');
    assert.ok(await downloads.count(), "A stable APK release link is required");
    const other = new URL(en ? "./" : "en/", base);
    assert.ok(await page.locator('a[href]').evaluateAll((ns, href) =>
      ns.some(n => n.href === href), other.href), "Cross-language route respects Pages base path");
    assert.deepEqual(await page.locator('a[href^="#"]').evaluateAll(ns =>
      ns.filter(n => n.hash && !document.getElementById(decodeURIComponent(n.hash.slice(1))))
        .map(n => n.hash)), [], "Every local anchor exists");
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1),
              "No horizontal overflow");
    const faq = page.locator("details").last();
    const wasOpen = await faq.evaluate(n => n.open);
    await faq.locator("summary").click();
    assert.notEqual(await faq.evaluate(n => n.open), wasOpen);
    if (javaScriptEnabled) {
      const canvas = page.locator("canvas[data-scene]");
      assert.equal(await canvas.count(), 1);
      const button = page.locator("[data-story-motion]");
      await button.scrollIntoViewIfNeeded();
      const initial = mobile ? "false" : "true";
      await page.waitForFunction(initial =>
        document.querySelector("[data-story-motion]")?.getAttribute("aria-pressed") === initial, initial);
      await button.click();
      await page.waitForFunction(initial =>
        document.querySelector("[data-story-motion]")?.getAttribute("aria-pressed") !== initial, initial);
      await button.click();
      assert.equal(await button.getAttribute("aria-pressed"), initial);
      for (const id of ids) {
        await page.locator(`[data-story-step="${id}"]`).evaluate(n =>
          n.scrollIntoView({ behavior: "instant", block: "center" }));
        await page.waitForFunction(id =>
          document.querySelector("canvas")?.dataset.scene === id, id);
      }
    }
    await page.locator('a[hreflang="' + (en ? "zh-CN" : "en") + '"]').first().click();
    await page.waitForURL(other.href);
    assert.match(await page.locator("html").getAttribute("lang"), en ? /^zh/i : /^en/i);
    assert.deepEqual(problems, []);
    console.log(`PASS: ${locale}, ${mobile ? "mobile / reduced motion" : "desktop"}, JavaScript ${javaScriptEnabled ? "on" : "off"}`);
  } finally {
    await context.close();
  }
}

(async () => {
  const run = async (mobile, cases) => {
    const browser = await chromium.launch({
      ...(executablePath ? { executablePath } : { channel: "chrome" }),
      args: mobile ? ["--disable-webgl"] : ["--enable-unsafe-swiftshader"],
    });
    try { for (const settings of cases) await check(browser, { mobile, ...settings }); }
    finally { await browser.close(); }
  };
  await run(false, [{ locale: "zh-CN" }, { locale: "en-US" }]);
  await run(true, [
    { locale: "zh-CN" },
    { locale: "zh-CN", javaScriptEnabled: false },
    { locale: "en-US", javaScriptEnabled: false },
  ]);
})().catch(e => { console.error(e); process.exitCode = 1; });
