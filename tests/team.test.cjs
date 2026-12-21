const assert=require('node:assert/strict'),P=require('../app/src/main/assets/team.js');
const team=P.roles.map(([name,role,stage],i)=>({id:'agt_'+i,name,role,stage}));
assert.deepEqual(P.match([{label:'raeye'},{label:'RAEYE'},{label:'x',agentId:'agt_2'},{label:'RASCOUT'}],team),['','','agt_2','agt_1']);
assert.throws(()=>P.project('abc','own','X','brief',team.slice(1)));
async function test(store){
 let p=P.project('abc','own','Inventory','Build a stock management system',team);
 let saved='',sends=0,disconnected=true,history=[],members=[{id:'own'},...team],next=0;
 const save=()=>saved=JSON.stringify(p);
 async function post(key,sender,recipient,content){
  const raw={thread_id:'thr_a',sender_id:sender,content,id:'msg_'+(++next),request_hash:JSON.stringify([recipient,content]),recipients:[recipient],mentions:[recipient],idempotency_key:key,type:'text'};
  if(store)return store.put(raw);
  const prev=history.find(m=>m.idempotency_key===key&&m.sender_id===sender);
  if(prev){assert.equal(prev.content,content);return {message:prev,replayed:true}}
  raw.seq=history.length+1;history.push(raw);return {message:raw};
 }
 async function api(op,o){
  assert.equal(o.owner,'own');
  if(op==='group')return {thread:{id:'thr_a',members}};
  if(op==='read')return {thread:{members},...store?await store.listThread(o.thread,o.after,2):{items:history.slice(o.after,o.after+2),has_more:history.length>o.after+2}};
  assert.equal(op,'send');assert(Buffer.byteLength(o.content)<=16384);
  const r=await post(o.key,'own',o.agent,o.content);
  if(!r.replayed)sends++;
  if(disconnected){disconnected=false;throw Error('timeout')}
  return r;
 }
 const tick=()=>P.step(p,api,save,id=>id==='agt_4'?0:60);
 await assert.rejects(tick,/timeout/);
 p=JSON.parse(saved);assert.equal(p.tasks[0].state,'sending');
 await tick();assert.equal(sends,1);
 await post('unauthorized','agt_3','own','[SELESAI ams-abc-0] bad');await post('ordinary','agt_0','own','hi');
 await tick();assert.equal(p.tasks[0].state,'waiting');
 p.paused=true;await tick();assert.equal(sends,1);p.paused=false;
 members.push({id:'other'});await assert.rejects(tick,/berubah/);members.pop();
 for(let i=0;i<7;i++){
  const active=p.tasks.filter(t=>t.state==='waiting');assert(active.length);
  assert(active.every(t=>t.stage===i&&t.agent!=='agt_4'));
  for(const t of active)await post('answer'+t.key,t.agent,'own','[SELESAI '+t.key+'] result '+t.role);
  await tick();
 }
 assert(p.finished);assert.equal(sends,10);await tick();assert.equal(sends,10);
 assert.equal(p.tasks.at(-1).output,'result Integrasi dan laporan akhir');
 console.log('PASS 9 agents, 7 stages, 10 assignments, recovery, quota handoff, member guard, spoof rejection, final report');
}
module.exports=test;
if(require.main===module)test().catch(e=>{console.error(e);process.exit(1)});
