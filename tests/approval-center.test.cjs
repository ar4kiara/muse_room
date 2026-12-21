const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const base='app/src/main/',src=fs.readFileSync(base+'assets/muse-observer.js','utf8');
const now=Date.now(),host='publicdocs.org';
const approval={approvalId:'appr-1',host,policySubject:'web.access',serverPresentation:{decisionOptions:[{kind:'allow_once',label:{kind:'allow_once'}},{kind:'deny',label:{kind:'deny'}}]}};
const copy=x=>JSON.parse(JSON.stringify(x));
function el(text,attrs={}){return {innerText:text,disabled:false,getClientRects:()=>[1],getAttribute:k=>attrs[k]??null,matches:s=>s==='[data-testid="hatch-inline-approval-card"]',querySelectorAll:()=>[],click(){this.clicked=(this.clicked||0)+1}};}
const card=el('Access '+host+'?\nThe assistant wants to open this website.\nAllow once\nDeny',{'data-hatch-approval-surface':'chat'});
const b=el('Allow once',{'data-hatch-approval-primary-action':'true'}),deny=el('Deny');card.querySelectorAll=()=>[b,deny];
const root={return:null,stateNode:{},memoizedProps:{}},provider={return:root,memoizedProps:{}},cardFiber={return:provider,memoizedProps:{approval}},buttonFiber={return:cardFiber,key:'appr-1-cta-0-allow_once',memoizedProps:{}};
root.stateNode.current=root;root.child=provider;provider.child=cardFiber;cardFiber.child=buttonFiber;
card.__reactFiber$fixture=cardFiber;b.__reactFiber$fixture=buttonFiber;
const query={state:{status:'success',fetchStatus:'idle',dataUpdatedAt:now,data:{pending:[copy(approval),{...copy(approval),approvalId:'appr-2'}],recent:[]}}};
provider.memoizedProps.value={getQueryCache:()=>({getAll:()=>[query]})};
const ctx={window:{AraMuse:{postMessage(){}},addEventListener(){}},document:{readyState:'loading',addEventListener(){},querySelector:()=>card,body:el(''),querySelectorAll:s=>s.includes('hatch-inline-approval-card')?[card]:[]},location:{origin:'https://muse.ai'},Date};
vm.createContext(ctx);
vm.runInContext(src.replace(/\}\)\(\);\s*$/,'globalThis.t={plainSite,safeOneTimeButton,verifiedCandidate,pendingApprovals,validHost,approvalCards};})();'),ctx);
assert.equal(ctx.t.pendingApprovals().length,2);
assert.equal(ctx.t.verifiedCandidate(card,ctx.t.pendingApprovals()).id,'appr-1');
assert.equal(ctx.window.araApproveTrusted('appr-1',host,'web.access'),true);
assert.equal(ctx.window.araApproveTrusted('appr-1',host,'web.access'),false);
assert.equal(b.clicked,1);
assert.equal(ctx.t.verifiedCandidate(card,null),null);
assert.equal(ctx.t.verifiedCandidate(card,[{...copy(approval),host:'other.org'}]),null);
assert.equal(ctx.t.verifiedCandidate(card,[{...copy(approval),policySubject:'network.access'}]),null);
for(const policySubject of ['connector.browser.page.upload','connector.gmail.send','connector.browser.page.goto','web.access.all','unknown'])assert.equal(ctx.t.plainSite({...approval,policySubject}),null,policySubject);
for(const x of [{...approval,payment:true},{...approval,payloadPreview:'Upload file'},{...approval,decidedAtMs:1},{...approval,serverPresentation:{...approval.serverPresentation,payloadType:'purchase'}}])assert.equal(ctx.t.plainSite(x),null);
for(const host of ['*.publicdocs.org','https://publicdocs.org','127.0.0.1','x.local','x.internal','bad.com/path','bad.com:443'])assert.equal(ctx.t.validHost(host),false);
const savedText=card.innerText;
for(const text of ['Open publicdocs.org to upload?','Access publicdocs.org?\nSend file','Access other.org?','Access publicdocs.org?\nAllow all web access']){card.innerText=text;assert.equal(ctx.t.safeOneTimeButton(card,approval),null,text);}
card.innerText=savedText;
for(const label of [{kind:'allow_always'},{kind:'allow_once',scope:'connector_all_actions'},{kind:'allow_all_web_access_for_this_task'}]){const bad=copy(approval);bad.serverPresentation.decisionOptions[0].label=label;assert.equal(ctx.t.safeOneTimeButton(card,bad),null);}
query.state.dataUpdatedAt=now-180000;assert.equal(ctx.t.pendingApprovals(),null);
query.state.dataUpdatedAt=now;query.state.data.pending=[];assert.equal(ctx.t.pendingApprovals().length,0);
const java=fs.readFileSync(base+'java/com/ara/musestudio/MainActivity.java','utf8');
assert.match(java,/if\(hosts==null\|\|hosts.length\(\)==0\|\|!approvalActive/);
assert.match(java,/seen.contains\(approval\)/);assert.match(java,/recent>=3/);
assert.match(java,/reviewRetry\(id,target,action,gen,0\)/);
assert.match(java,/approvalHosts","approvalLog"/);
const html=fs.readFileSync(base+'assets/dashboard.html','utf8');
assert.match(html,/Auto izin situs · Uji coba/);assert.match(html,/Klik dikirim; belum terverifikasi/);
console.log('Loaded pending cache, strict site candidate, negative fixtures, dedup, and review wiring passed.');


// Execute exactly the closure injected by the invitation service, without a native bridge.
const inviteDoc={...ctx.document,querySelector:s=>s==='[data-testid]'?card:null};
const invite={window:{},document:inviteDoc,location:{origin:'https://muse.ai',pathname:'/',hash:'',search:''},Date};
vm.createContext(invite);
function inspect(before,allow,h=host){
 return vm.runInContext('(function(amsPairing){return '+src.trim()+'\n})('+JSON.stringify({host:h,before,allow,sent:now-500})+')',invite);
}
approval.host=host;approval.policySubject='web.access';
query.state.dataUpdatedAt=Date.now();
query.state.data.pending=[];
assert.equal(inspect(true,false),'baseline');
query.state.data.pending=[copy(approval)];
const priorClicks=b.clicked;
assert.equal(inspect(false,false),'permission');
assert.equal(inspect(false,true,'different.org'),'permission');
assert.equal(b.clicked,priorClicks);
assert.equal(inspect(false,true),'allowed');
assert.equal(b.clicked,priorClicks+1);
assert.equal(inspect(false,true),'permission');
assert.equal(b.clicked,priorClicks+1);
delete inviteDoc.__amsPairAttempt;
inspect(true,false);
assert.equal(inspect(false,true),'permission');
assert.equal(b.clicked,priorClicks+1);
query.state.data.pending=[];
const connect=el('Lanjut sambungkan'),later=el('Nanti'),box=el('Mau lanjut sambungkan atau nanti?');
box.querySelectorAll=()=>[connect,later];connect.parentElement=box;later.parentElement=box;
inviteDoc.querySelectorAll=s=>s.startsWith('button')?[connect,later]:[];
assert.equal(inspect(false,true),'decision');
assert(!connect.clicked&&!later.clicked);
console.log('PASS pairing exact domain, opt-in, fresh ID only, manual decision');
