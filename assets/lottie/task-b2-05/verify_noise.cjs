// Usage: node verify_noise.cjs <directory containing playwright and lottie-web>
const fs = require('fs');
const path = require('path');
const modules = process.argv[2];
const { chromium } = require(path.join(modules, 'playwright'));
(async () => {
  const browser = await chromium.launch({channel: 'msedge', headless: true});
  const page = await browser.newPage({viewport: {width: 1000, height: 420}, deviceScaleFactor: 1});
  await page.setContent('<body style="margin:0;background:#08080a;color:#aaa;font:16px monospace"><div id="grid" style="display:flex"></div></body>');
  await page.addScriptTag({path: path.join(modules, 'lottie-web/build/player/lottie.min.js')});
  const read = name => JSON.parse(fs.readFileSync(path.join(__dirname, name), 'utf8'));
  const result = await page.evaluate(async ({noise, restore}) => {
    const players = [];
    for (const progress of [0, .5]) {
      const panel = document.createElement('div');
      panel.style.cssText = 'width:500px;position:relative;padding-top:40px';
      panel.innerHTML = `<span style="position:absolute;top:15px;left:30px">Restore ${progress * 100}%</span>`;
      document.getElementById('grid').append(panel);
      for (const [asset, opacity, frame] of [[restore, 1, progress * 60], [noise, 1-progress, 0]]) {
        const container = document.createElement('div');
        container.style.cssText = `position:absolute;top:40px;width:500px;height:340px;opacity:${opacity}`;
        panel.append(container);
        const player = lottie.loadAnimation({container, renderer:'svg', loop:false, autoplay:false, animationData:structuredClone(asset)});
        await new Promise(resolve => player.addEventListener('DOMLoaded', resolve));
        player.goToAndStop(frame, true);
        if (asset === noise) players.push(player);
      }
    }
    window.noisePlayers = players;
    return {loaded: players.length, pixelShapes: document.querySelectorAll('svg path').length};
  }, {noise: read('tutorial_noise_loop.json'), restore: read('tutorial_restore.json')});
  const out = path.join(__dirname, 'noise-previews');
  fs.mkdirSync(out, {recursive:true});
  await page.screenshot({path:path.join(out, 'noise-frame-0.png')});
  await page.evaluate(() => window.noisePlayers.forEach(p => p.goToAndStop(2, true)));
  await page.screenshot({path:path.join(out, 'noise-frame-2.png')});
  result.framesDiffer = !fs.readFileSync(path.join(out,'noise-frame-0.png')).equals(fs.readFileSync(path.join(out,'noise-frame-2.png')));
  result.renderer = 'lottie-web SVG / headless Edge';
  result.androidVerified = false;
  fs.writeFileSync(path.join(out,'verification.json'), JSON.stringify(result,null,2));
  console.log(JSON.stringify(result));
  await browser.close();
})().catch(error => { console.error(error); process.exit(1); });
