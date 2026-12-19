const { chromium } = require("playwright-core");
const assert = require("node:assert");
(async () => {
  for (const mobile of [false, true]) {
    const b = await chromium.launch({
      channel: "chrome",
      args: [mobile ? "--disable-webgl" : "--enable-unsafe-swiftshader"],
    });
    try {
      let p = await b.newPage({
        viewport: mobile
          ? { width: 390, height: 844 }
          : { width: 1440, height: 900 },
        reducedMotion: mobile ? "reduce" : "no-preference",
      });
      p.setDefaultTimeout(4500);
      let errors = [];
      p.on("pageerror", (e) => errors.push(e.message));
      await p.goto(process.env.SITE_URL ?? "http://127.0.0.1:4173/");
      await p.waitForFunction(
        () => document.querySelector("canvas").width !== 300,
      );

      assert.equal(
        await p.evaluate(
          () => !!document.querySelector("canvas").getContext("webgl"),
        ),
        !mobile,
      );
      assert(
        await p.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
      );
      await p.getByLabel(mobile ? "播放沙漏动画" : "暂停沙漏动画").click();
      await p.getByLabel(!mobile ? "播放沙漏动画" : "暂停沙漏动画").waitFor();
      await p.getByText("探索功能", { exact: false }).click();
      for (const title of [
        "专注模式",
        "应用与网页拦截",
        "本机复盘",
        "使用申请",
      ]) {
        let button = p.getByRole("button", { name: new RegExp(title) });
        await button.click();
        assert.equal(await button.getAttribute("aria-pressed"), "true");
      }
      await p.locator("summary").last().click();
      assert.equal(await p.locator("details[open]").count(), 2);
      assert.deepEqual(errors, []);
      console.log(mobile ? "Mobile Canvas 2D passed" : "Desktop WebGL passed");
    } finally {
      await b.close();
    }
  }
})();
