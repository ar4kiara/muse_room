const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const P=require('../app/src/main/assets/team.js');
const team=[{id:'agt_K',name:'Kirana',role:'Ketua',stage:0},{id:'agt_B',name:'Banyu',role:'Riset',stage:1}];
const thread={id:'thr_1',members:[{id:'owner'},...team]};
let p=P.project('1234567890abcdef01','owner','Demo','Buat laporan',team);
const history=[],sends=new Map();
let seq=0;
function tick(drop=false){
 const api={postMessage(raw){
  const req=JSON.parse(raw);assert.equal(req.token,'current');p=req.project;
  if(req.op==='finish')return;
  let reply;
  if(req.op==='group')reply={thread};
  else if(req.op==='read')reply={thread,items:history.filter(m=>m.seq>req.after)};
  else if(req.op==='send'){
   if(!sends.has(req.key))sends.set(req.key,{id:'msg_'+ ++seq,seq,thread_id:thread.id});
   reply={message:sends.get(req.key)};
   if(drop){w.projectResponse(req.id,'Koneksi putus',null);return}
  }else throw Error(req.op);
  w.projectResponse(req.id,'',reply);
 }};
 const w={ProjectBridge:api},ctx=vm.createContext({window:w});
 for(const file of ['team.js','project-runner.js'])vm.runInContext(fs.readFileSync('app/src/main/assets/'+file,'utf8'),ctx);
 assert.equal(w.projectReady,true);
 return w.runProject('current',p,{});
}
(async()=>{
 await tick(true);assert.equal(p.tasks[0].state,'sending');
 await tick();assert.equal(sends.size,1);
 for(let i=0;i<3;i++){
  let t=p.tasks[i];assert.equal(t.state,'waiting');
  history.push({seq:++seq,id:'reply'+seq,thread_id:thread.id,sender_id:t.agent,type:'text',content:'[SELESAI '+t.key+'] laporan '+i});
  await tick();
 }
 assert.equal(sends.size,3);assert(p.finished);assert.equal(p.tasks[2].output,'laporan 2');
 await tick();assert.equal(sends.size,3);
 console.log('PASS service runner without DOM, fresh context per tick, restart recovery, aliases and completion');
})().catch(e=>{console.error(e);process.exit(1)});
