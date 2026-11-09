// Usage: node verify_ripple.cjs <node_modules containing playwright and lottie-web>
const fs = require('fs'), path = require('path');
const modules = process.argv[2];
(async () => {
  const browser = await require(path.join(modules,'playwright')).chromium.launch({channel:'msedge',headless:true});
  const page = await browser.newPage({viewport:{width:960,height:350}});
  await page.setContent('<body style="margin:0;background:#08080a;color:#aaa;font:16px monospace"><div id="grid" style="display:flex"></div></body>');
  await page.addScriptTag({path:path.join(modules,'lottie-web/build/player/lottie.min.js')});
  const read = file => JSON.parse(fs.readFileSync(path.join(__dirname,file),'utf8'));
  await page.evaluate(async ({ripple,wave}) => {
    window.players=[];
    for (const [label,alpha] of [['Unstable (alpha 0.30)',.30],['Holding (alpha 1.00)',1]]) {
      const box=document.createElement('div'); box.style.cssText='width:480px;height:350px;position:relative';
      box.innerHTML=`<span style="position:absolute;top:15px;left:20px">${label}</span>`; document.getElementById('grid').append(box);
      for(const [data,opacity] of [[ripple,alpha],[wave,1]]) {
        const host=document.createElement('div'); host.style.cssText=`position:absolute;top:45px;width:480px;height:300px;opacity:${opacity}`;box.append(host);
        const player=lottie.loadAnimation({container:host,renderer:'svg',autoplay:false,loop:false,animationData:structuredClone(data)});
        await new Promise(resolve=>player.addEventListener('DOMLoaded',resolve)); player.goToAndStop(20,true); window.players.push(player);
      }
    }
  },{ripple:read('p1_ripple_loop.json'),wave:read('p1_wave_stable.json')});
  const out=path.join(__dirname,'ripple-previews');fs.mkdirSync(out,{recursive:true});
  for(const frame of [20,40,119.9,0]) {
    await page.evaluate(f=>window.players.forEach(p=>p.goToAndStop(f,true)),frame);
    await page.screenshot({path:path.join(out,`frame-${frame}.png`)});
  }
  const differ=!fs.readFileSync(path.join(out,'frame-20.png')).equals(fs.readFileSync(path.join(out,'frame-40.png')));
  fs.writeFileSync(path.join(out,'verification.json'),JSON.stringify({renderer:'lottie-web SVG / Edge',framesDiffer:differ,androidVerified:false,brightness:'Preview simulates Compose alpha; Android state binding still required'},null,2));
  console.log({framesDiffer:differ});await browser.close();
})().catch(e=>{console.error(e);process.exit(1)});
