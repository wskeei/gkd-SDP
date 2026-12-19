const assert = require("node:assert/strict");
const { chromium } = require("playwright-core");
const base = new URL(process.env.SITE_URL || "http://127.0.0.1:4173/");
const ids = ["hourglass", "phone", "ring", "barrier", "rhythm", "logo"];
const executablePath = process.env.CHROME_BIN;

async function check(browser, { locale, mobile, javaScriptEnabled = true }) {
  const context = await browser.newContext({
    javaScriptEnabled, locale,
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
    assert.equal((await page.goto(url.href)).status(), 200);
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
  await run(true, [{ locale: "zh-CN" }, { locale: "en-US", javaScriptEnabled: false }]);
})().catch(e => { console.error(e); process.exitCode = 1; });
