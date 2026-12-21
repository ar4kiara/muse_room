const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const observer=fs.readFileSync('app/src/main/assets/muse-observer.js','utf8');
const html=fs.readFileSync('app/src/main/assets/dashboard.html','utf8');
const source=html.split('<script>')[1].split('</script>')[0];
const received=[];
const sandbox={window:{AraMuse:{postMessage:s=>received.push(JSON.parse(s))},addEventListener(){}},document:{readyState:'loading',addEventListener(){},querySelectorAll(){return []},querySelector(){return null},body:null},location:{origin:'https://muse.ai'}};
vm.createContext(sandbox);
vm.runInContext(observer.replace(/\}\)\(\);\s*$/,'globalThis.test={normalizeQuota,parseQuotaResponse,publishQuota};})();'),sandbox);
const q=sandbox.test.normalizeQuota({usage:{percentUsed:0},usageRowLabel:'Paket gratis',statusSubtitle:'Batas mingguan diatur ulang pada 13 Des',topupRowValueLabel:'0% digunakan (sisa 1 M token)',topupRowLabel:'Permanent',topupTotal:1000000,topupBalance:1000000});
assert.equal(q.weekly,0);assert.equal(q.additional,0);assert.equal(q.plan,'Paket gratis');assert.equal(q.permanent,true);assert.match(q.additionalText,/1 M token/);
const en=sandbox.test.parseQuotaResponse('1:{"subscription":{"usage":{"percentUsed":74},"statusSubtitle":"Weekly limit resets on Dec 13","tier":{"name":"Free"},"topupTotal":1000000,"topupBalance":500000,"topupRowValueLabel":"50% used (500K left)"}}');
assert.equal(en.weekly,74);assert.equal(en.additional,50);assert.equal(en.plan,'Free');assert.equal(en.permanent,false);
assert.equal(sandbox.test.normalizeQuota({}),null);
sandbox.test.publishQuota(q,true);assert.ok(received[0].quota.syncedAt>0);
sandbox.test.publishQuota({...q,weekly:23});
assert.equal(received[1].quota.source,'page');
assert.equal(received[1].quota.syncedAt,undefined);
const section=source.slice(source.indexOf('function statusTags(a)'),source.indexOf('function renderApproval()'));
const ui=new Function('esc','ic','formatMoment',section+'\nreturn quotaHtml;')(v=>String(v??''),()=>'',()=>'08 Des, 13:50');
const display=ui({id:'test',cookie:true,quota:{...q,syncedAt:123}});
for(const field of ['Kuota Token','Paket gratis','Weekly','Additional · Permanen','0% used','1 M token','13 Des','Sync 08 Des']) assert.ok(display.includes(field),field);
assert.ok(ui({id:'test',cookie:true}).includes('Menunggu sinkronisasi'));
console.log('Quota parsing and full-card rendering checks passed.');

async function runSession(key,fetch,check=false,usage='',path='/'){
  const result=[];
  const window={__araAction:key,fetch:async(url,opt)=>url.startsWith('/api/session')&&!check?{ok:true,json:async()=>({vm_id:'mock'})}:fetch(url,opt),AraQuota:{postMessage:s=>result.push(JSON.parse(s))}};
  const document={readyState:'complete',body:{innerText:usage,getClientRects:()=>[1]},querySelector:()=>null,querySelectorAll:sel=>sel==='script[src]'?[{src:'https://other.invalid/_next/static/a.js'},{src:'/_next/static/app.js'}]:[]};
  vm.runInNewContext(observer,{window,document,setTimeout:fn=>fn(),location:{origin:'https://muse.ai',href:'https://muse.ai'+path,pathname:path},URL,AbortSignal,performance:{getEntriesByType:()=>[]}});
  await new Promise(resolve=>setImmediate(resolve));
  assert.equal(result.length,1);
  return result[0];
}
(async()=>{
  const key='b'.repeat(40),calls=[];
  const reply=body=>({ok:true,text:async()=>body});
  function session(percent){return async(url,options)=>{
    calls.push(url);
    assert.equal(options.credentials,'same-origin');
    assert.equal(options.redirect,'error');
    if(options.method==='POST'){
      assert.equal(options.headers['Next-Action'],key);
      return reply('1:'+JSON.stringify({subscription:{usage:{percentUsed:percent}}}));
    }
    if(url==='/')return reply('<script src="https://other.invalid/_next/static/a.js"></script><script async src="/_next/static/app.js"></script>');
    assert.equal(url,'https://muse.ai/_next/static/app.js');
    return reply('"'+key+'", "fetchSubscriptionAction"');
  }}
  const deniedUsage=await runSession(key,async()=>({ok:false,status:401}));
  assert.equal(deniedUsage.status,"quota401");assert.equal(deniedUsage.verified,true);
  for(const status of [401,403,429]){
    let n=0;
    const blocked=await runSession(key,async()=>{n++;return {status,ok:false}},true);
    assert.equal(blocked.status,String(status));assert.equal(n,1);
  }
  const first=await runSession('',session(0));
  assert.equal(first.quota.weekly,0);
  assert.equal(first.actionId,key);
  assert.equal((await runSession(first.actionId,session(87))).quota.weekly,87);
  assert.deepEqual(calls,['https://muse.ai/_next/static/app.js','/','/']);
  for(let i=0;i<9;i++){
    const x=await runSession(key,async url=>url==='/'?reply('1:'+JSON.stringify({data:{subscription:{usage:{percent_used:i*10}}}})):{ok:false,status:404},false,'','/chat');
    assert.equal(x.quota.weekly,i*10);assert.equal(x.quota.source,'server');
  }
  const dom=await runSession('',async()=>reply('missing'),false,'Usage\n40% used');
  assert.equal(dom.quota.source,'page');assert.equal(dom.quota.syncedAt,undefined);
  assert.equal((await runSession('',async()=>reply('missing'))).status,'action');
  assert.equal((await runSession(key,async()=>reply('missing'))).status,'format');
  const old=ui({cookie:true,quota:{...q,weekly:40,source:'server',syncedAt:123},failure:'Kuota belum tersedia'});
  assert.ok(old.includes('Data terakhir')&&old.includes('60% sisa')&&!old.includes('Kuota belum tersedia'));
  console.log('9 isolated response fixtures, route fallback, cache and page diagnostics passed');
  assert.equal((await runSession(key,async()=>{throw Error('offline')})).status,'network');
  assert.equal((await runSession('',async()=>reply('<html>Login</html>'))).quota,undefined);
  assert.ok(html.includes('data-action="syncAllQuotas"'));
  console.log('Quota-only session fixtures passed');
})().catch(e=>{console.error(e);process.exitCode=1});

const panel={esc:String,Date};
vm.createContext(panel);
vm.runInContext(source.slice(source.indexOf('let sortQuota'),source.indexOf('function referenceHeader')),panel);
assert.equal(panel.networkState('HTTP 500'),'Gangguan server');
assert.equal(panel.networkState('HTTP 401'),'Akses dibatasi');
assert.equal(panel.networkState('HTTP 200'),'Online');
const fresh={verified:true,id:'a',label:'A',quota:{weekly:20,syncedAt:Date.now(),source:'server'}};
assert.equal(panel.available(fresh),80);
assert.equal(panel.available({...fresh,verified:false}),-1);
assert.equal(panel.available({...fresh,failure:'network'}),-1);
assert.equal(panel.available({...fresh,quota:{...fresh.quota,syncedAt:1}}),-1);
assert.match(panel.toolsQuota([fresh]),/80%/);
assert.match(panel.pilots({accounts:[{...fresh,agentId:'agt_x',agent:'Tester'}]}),/autoProfile/);
assert.match(panel.historyPanel([{label:'A',history:[{date:'2026-12-19',used:50}]}]),/7 hari/);
const tools=fs.readFileSync('app/src/main/assets/room-tools.js','utf8');
new vm.Script(tools);
assert.ok(tools.includes("await check();\n           await api('/messages'"));
console.log('Studio v0.4.1: freshness, status, recommendation, pilot and Room tool checks passed');

