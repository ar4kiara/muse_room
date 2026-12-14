const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const root='app/src/main/',java=fs.readFileSync(root+'java/com/ara/musestudio/MainActivity.java','utf8'),html=fs.readFileSync(root+'assets/dashboard.html','utf8');
assert.match(java,/FileChooserParams.MODE_OPEN_MULTIPLE/);assert.match(java,/Intent.EXTRA_ALLOW_MULTIPLE,true/);assert.match(java,/data.getClipData\(\)/);assert.match(java,/"content".equals\(u.getScheme\(\)\)/);assert.match(java,/fileOwner==v\)finishFileChoice\(null\)/);
assert.match(java,/blankRetried.add\(v\);notifyUser/);assert.match(java,/if\(!second\).*?probeBlank\(v,gen,true\)/s);assert.match(java,/return MUSE.equals\(url\)\|\|\(MUSE\+"\/"\).equals\(url\)/);assert.match(java,/fileCallback!=null\|\|blankRetried.contains/);assert.match(java,/assetCache.get\(name\)/);
const probe=java.match(/BLANK_PROBE="([^"]+)";/)[1];
const doc={readyState:'complete',body:{innerText:'',querySelector:()=>null}};assert.equal(vm.runInNewContext(probe,{document:doc}),true);
doc.body.innerText='Login';assert.equal(vm.runInNewContext(probe,{document:doc}),false);doc.body.innerText='';doc.body.querySelector=()=>({});assert.equal(vm.runInNewContext(probe,{document:doc}),false);
const start=html.indexOf('function remainingQuota('),end=html.indexOf('function quotaHtml(',start);const ctx={};vm.createContext(ctx);vm.runInContext(html.slice(start,end),ctx);assert.equal(ctx.remainingQuota(0),'100% sisa');assert.equal(ctx.remainingQuota(100),'0% sisa');assert.equal(ctx.remainingQuota(74),'26% sisa');assert.equal(ctx.remainingQuota(null),'—');assert.equal(ctx.remainingQuota(101),'—');
console.log('Multi-file selection, conservative blank recovery, asset cache and remaining quota checks passed.');
