const {run,room}=require('../server/runner.cjs'),fs=require('node:fs'),assert=require('node:assert/strict');
const dir=fs.mkdtempSync(require('node:os').tmpdir()+'/ams-'),file=dir+'/plan.json';
const plan={id:'012345678901234567',owner:'own',title:'Demo',brief:'Brief',team:['agt_a','agt_b'].map((id,stage)=>({id,name:id,role:'Test',stage}))};
fs.writeFileSync(file,JSON.stringify(plan));
let calls=0,seq=0,items=[],first=true;
const thread={id:'group',members:[{id:'own'},...plan.team]};
const api=room('test',async(url,o)=>{
 const path=new URL(url).pathname.split('/v1/')[1],body=JSON.parse(o.body||'null');
 assert.equal(o.redirect,'error');
 if(path==='messages'){
  assert.equal(o.headers['Idempotency-Key'],'ams-'+plan.id+'-'+calls++);
  const message={id:'m'+seq,seq:++seq,thread_id:'group'};
  items.push({id:'m'+seq,seq:++seq,type:'text',thread_id:'group',sender_id:body.mentions[0],content:'[SELESAI '+o.headers['Idempotency-Key']+'] ok'});
  return {ok:true,json:()=>({message})};
 }
 if(path==='threads'){assert(first);first=false}
 return {ok:true,json:()=>path==='me'?{principal:{id:'own',kind:'owner'}}:{thread,items}};
});
(async()=>{
 await assert.rejects(api('read',{owner:'other'}));
 for(let i=0;i<5;i++)await run(file,api,true);
 assert.equal(calls,3);assert(JSON.parse(fs.readFileSync(file+'.state')).finished);
 console.log('PASS server owner check, stage progression, restart, no repeat');
})().finally(()=>fs.rmSync(dir,{recursive:true,force:true}));
