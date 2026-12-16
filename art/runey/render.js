// Draws every layer of runey-layers.html to a PNG for the plugin (needs Node and Playwright):
//   node art/runey/render.js
// The PNGs go to src/main/resources/com/runecraftcompanion/runey/<name>.png
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');

(async () =>
{
	const out = path.join(__dirname, '../../src/main/resources/com/runecraftcompanion/runey');
	fs.mkdirSync(out, { recursive: true });
	const browser = await chromium.launch();
	const page = await browser.newPage({ deviceScaleFactor: 1 });
	await page.goto('file://' + path.join(__dirname, 'runey-layers.html'));
	for (const layer of await page.$$('svg[data-name]'))
	{
		const name = await layer.getAttribute('data-name');
		await layer.screenshot({ path: path.join(out, name + '.png'), omitBackground: true });
	}
	await browser.close();
})();
