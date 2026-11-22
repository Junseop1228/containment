// node verify.cjs <absolute playwright module path>
const fs=require('fs'),path=require('path');
(async()=>{
 const browser=await require(process.argv[2]).chromium.launch({channel:'msedge',headless:true});
 const page=await browser.newPage({viewport:{width:390,height:844}});const errors=[];page.on('pageerror',e=>errors.push(String(e)));
 await page.goto('file:///'+path.join(__dirname,'preview.html').replaceAll('\\','/'));
 await page.evaluate(()=>window.ready);
 const out=path.join(__dirname,'previews');fs.mkdirSync(out,{recursive:true});
 const names=fs.readdirSync(__dirname).filter(n=>/^p3_darkroom_.*\.json$/.test(n)&&!/(veritas|lux|mea)/.test(n));
 for(const n of names){await page.evaluate(n=>window.showAsset(n.replace('.json',''),60),n);if(!await page.locator('#art svg').count())throw Error('No SVG: '+n)}
 for(const frame of [0,15,45,75,105,120]){
  await page.evaluate(f=>window.showAsset('p3_darkroom_remember_exposure',f),frame);
  await page.locator('.phone').screenshot({path:path.join(out,`exposure-${frame}.png`)});
 }
 await page.evaluate(()=>window.showAsset('p3_darkroom_success',110));await page.locator('.phone').screenshot({path:path.join(out,'success.png')});
 for(const stage of ['remember','our','days']){
  await page.evaluate(s=>window.selectStage(s),stage);
  await page.locator('#collect').click();
  await page.locator('.phone').screenshot({path:path.join(out,`${stage}.png`)});
 }
 const widths=[];
 for(const [width,height] of [[360,640],[390,844]]){
  await page.setViewportSize({width,height});await page.evaluate(()=>window.showAsset('p3_darkroom_remember_exposure',60));
  const fit=await page.evaluate(()=>{const p=document.querySelector('.phone'),a=document.querySelector('#art').getBoundingClientRect();return {overflow:p.scrollHeight>p.clientHeight||p.scrollWidth>p.clientWidth,artHeight:a.height}});
  if(fit.overflow||fit.artHeight<=0)throw Error('Mobile layout overflow');widths.push({width,height,...fit});
  await page.locator('.phone').screenshot({path:path.join(out,`mobile-${width}x${height}.png`)});
 }
 const copiesMatch=names.every(n=>fs.readFileSync(path.join(__dirname,n)).equals(fs.readFileSync(path.resolve(__dirname,'../../../app/src/main/assets/lottie',n))));
 const framesDiffer=!fs.readFileSync(path.join(out,'exposure-15.png')).equals(fs.readFileSync(path.join(out,'exposure-45.png')));
 const report={renderer:'lottie-web SVG / headless Edge',assetsLoaded:names.length,errors,copiesMatch,framesDiffer,mobileLayouts:widths,androidVerified:false};
 fs.writeFileSync(path.join(out,'verification.json'),JSON.stringify(report,null,2));console.log(report);await browser.close();
 if(errors.length||!copiesMatch||!framesDiffer)process.exit(1);
})().catch(e=>{console.error(e);process.exit(1)});
