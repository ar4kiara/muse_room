const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const base='app/src/main/',root=base+'java/com/ara/musestudio/';
const obs=fs.readFileSync(base+'assets/muse-observer.js','utf8');
function elem(text,visible=true){return {innerText:text,getClientRects:()=>visible?[1]:[],getAttribute:()=>'',querySelectorAll:()=>[],contains:()=>false,parentElement:null,disabled:false};}
const body=elem('');
function pair(text,y,n){const card=elem(text),yes=elem(y),no=elem(n);yes.parentElement=no.parentElement=card;card.parentElement=body;card.querySelectorAll=()=>[yes,no];return [card,yes,no];}
const [card,y,n]=pair('Ada pesan ARA baru yang ditahan untuk keputusan kamu. Mau saya proses dan balas pesan ini, atau tetap ditahan?','Ya, proses dan balas pesan itu','Tidak, biarkan ditahan');
const [plain,py,pn]=pair('Hapus profil?','Confirm','Cancel');
const [unrelated,uy,un]=pair('Pilih warna','Ya, lanjutkan','Tidak, biarkan');
const sandbox={window:{AraMuse:{postMessage(){}},addEventListener(){}},document:{readyState:'loading',addEventListener(){},body,querySelectorAll:()=>[y,n,py,pn,uy,un]},location:{origin:'https://muse.ai'}};
vm.createContext(sandbox);vm.runInContext(obs.replace(/\}\)\(\);\s*$/,'globalThis.check=decisionCards;})();'),sandbox);
assert.equal(sandbox.check().length,1);assert.equal(sandbox.check()[0],card);y.disabled=true;assert.equal(sandbox.check().length,0);
const html=fs.readFileSync(base+'assets/dashboard.html','utf8'),s=html.indexOf('function pendingPanel('),e=html.indexOf('function renderApproval()',s);
const ctx={esc:s=>String(s)};vm.createContext(ctx);vm.runInContext(html.slice(s,e),ctx);
assert.match(ctx.pendingPanel({wakePilotId:'x',accounts:[],pendingMonitor:{}}),/Belum ada hasil/);
const data={wakePilotId:'x',accounts:[{id:'x',label:'raeye'}],pendingMonitor:{id:'x',count:1,overdue:1,latest:80,observedAt:100000}};
assert.match(ctx.pendingPanel(data,100000),/1 belum di-ACK/);assert.match(ctx.pendingPanel(data,200000),/data lama/);assert.match(ctx.pendingPanel(data,100000),/bukan berarti pasti/);
const p=fs.readFileSync(root+'PendingMonitor.java','utf8'),pilot=fs.readFileSync(root+'WakePilot.java','utf8');
assert.match(p,/GRACE_MS=120000/);assert.match(p,/alertSeq<=state.getLong/);assert.match(p,/owner.equals\(m.optString\("sender_id"\)\)/);
assert.match(pilot,/pendingMonitor.observe\(id,run,agent,ownerId,box\)/);assert.doesNotMatch(p,/\/api\/|ack\(/);
console.log('Pending vs decision fixtures, stale status and notification dedup wiring passed.');
