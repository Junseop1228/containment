// node verify.cjs <playwright module path> <lottie player script>
const fs = require('fs'), path = require('path');
(async () => {
  const browser = await require(process.argv[2]).chromium.launch({channel:'msedge',headless:true});
  const page = await browser.newPage({viewport:{width:1280,height:1620},deviceScaleFactor:1});
  const errors=[]; page.on('pageerror',e=>errors.push(String(e)));
  await page.setContent('<body style="margin:0;background:#08080a;color:#bbc4d3;font:16px monospace"><div id="grid" style="display:grid;grid-template-columns:640px 640px"></div></body>');
  await page.addScriptTag({path:process.argv[3]});
  const names=['p3_veritas_bright_loop','p3_veritas_dark_loop','p3_lux_bright_loop','p3_lux_dark_loop','p3_mea_bright_loop','p3_mea_dark_loop','p3_reader_idle_loop','p3_reader_success'];
  const data=names.map(n=>JSON.parse(fs.readFileSync(path.join(__dirname,n+'.json'),'utf8')));
  await page.evaluate(async data=>{
    window.players=[];
    for(const d of data){
      const box=document.createElement('div');box.style.cssText='height:405px';
      const label=document.createElement('div');label.style.cssText='padding:20px 44px 0';label.textContent=d.nm.replaceAll('_',' ');box.append(label);
      const host=document.createElement('div');host.style.cssText='width:640px;height:348px';box.append(host);document.getElementById('grid').append(box);
      const p=lottie.loadAnimation({container:host,renderer:'svg',autoplay:false,loop:false,animationData:d});
      await new Promise((resolve,reject)=>{p.addEventListener('DOMLoaded',resolve);p.addEventListener('data_failed',()=>reject(Error('Lottie data failed')))});
      p.goToAndStop(60,true);window.players.push(p);
    }
  },data);
  const out=path.join(__dirname,'previews');fs.mkdirSync(out,{recursive:true});
  await page.screenshot({path:path.join(out,'p3-states.png')});
  for(const f of [0,30,119]){
    await page.evaluate(f=>window.players.forEach(p=>p.goToAndStop(f,true)),f);
    await page.screenshot({path:path.join(out,`frame-${f}.png`)});
  }
  const copiesMatch=names.every(n=>fs.readFileSync(path.join(__dirname,n+'.json')).equals(fs.readFileSync(path.resolve(__dirname,'../../../app/src/main/assets/lottie',n+'.json'))));
  const framesDiffer=!fs.readFileSync(path.join(out,'frame-0.png')).equals(fs.readFileSync(path.join(out,'frame-30.png')));
  const report={assetsLoaded:data.length,renderer:'lottie-web 5.12.2 SVG / Edge',errors,copiesMatch,framesDiffer,androidVerified:false};
  fs.writeFileSync(path.join(out,'verification.json'),JSON.stringify(report,null,2));console.log(report);
  await browser.close();if(errors.length||!copiesMatch||!framesDiffer)process.exit(1);
})().catch(e=>{console.error(e);process.exit(1)});
