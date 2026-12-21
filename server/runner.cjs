'use strict';
const fs=require('node:fs'),P=require('../app/src/main/assets/team.js');
const base='https://ara-muse-room.ar4kiara-vps.workers.dev/api/v1/';
function project({id,owner,title,brief,team}){
 if(!/^[a-f0-9]{18}$/.test(id)||!owner||title.length>46||brief.length>900||
    !team.every(a=>/^agt_[a-zA-Z0-9_-]+$/.test(a.id)&&a.role?.trim()&&a.name&&Number.isInteger(a.stage)&&a.stage>=0&&a.stage<=5))
  throw Error('Periksa rencana');
 return P.project(id,owner,title,brief,team);
}
function room(token,request=fetch){
 if(!token)throw Error('AMS_OWNER_KEY diperlukan');
 async function call(path,body,key){
  const r=await request(base+path,{method:body?'POST':'GET',redirect:'error',signal:AbortSignal.timeout(20000),
   headers:{Authorization:'Bearer '+token,'User-Agent':'ARA-Muse-Studio/0.7.0 Room Project','Content-Type':'application/json',...(key?{'Idempotency-Key':key}:{})},
   body:body?JSON.stringify(body):undefined});
  if(!r.ok)throw Error('Room HTTP '+r.status);
  return r.json();
 }
 return async(op,o)=>{
  const {principal}=await call('me');
  if(principal.kind!=='owner'||principal.id!==o.owner)throw Error('Owner tidak cocok');
  switch(op){
   case 'groups':return call('threads?limit=30&after='+Number(o.after));
   case 'group':return call('threads',{kind:'group',title:o.title,members:o.members});
   case 'read':return call('threads/'+encodeURIComponent(o.thread)+'?limit=30&after='+Number(o.after));
   case 'send':return call('messages',{thread_id:o.thread,type:'text',content:o.content,mentions:[o.agent]},o.key);
   default:throw Error('Operasi tidak dikenal');
  }
 };
}
async function run(file,api,once=false){
 const read=f=>JSON.parse(fs.readFileSync(f,'utf8'));
 const plan=project(read(file)),path=file+'.state',lock=path+'.lock';
 fs.writeFileSync(lock,String(process.pid),{flag:'wx',mode:0o600});
 try{
  const p=fs.existsSync(path)?read(path):plan;
  if(['id','owner','team','title','brief'].some(k=>JSON.stringify(p[k])!==JSON.stringify(plan[k])))throw Error('Rencana berubah');
  function save(){
   fs.writeFileSync(path+'.tmp',JSON.stringify(p,null,2),{mode:0o600,flush:true});
   fs.renameSync(path+'.tmp',path);
  }
  let stop=false;
  const quit=()=>{stop=true};
  process.once('SIGINT',quit);process.once('SIGTERM',quit);
  try{
   do{
    await P.step(p,api,save,()=>null);
    console.log(p.tasks.map(t=>t.state).join(' / '));
    if(p.finished||once||stop||p.tasks.some(t=>t.state==='blocked'))break;
    for(let i=0;i<30&&!stop;i++)await new Promise(r=>setTimeout(r,1000));
   }while(!stop);
   return p;
  }finally{process.off('SIGINT',quit);process.off('SIGTERM',quit)}
 }finally{fs.unlinkSync(lock)}
}
module.exports={run,room,project};
if(require.main===module)Promise.resolve().then(()=>run(process.argv[2],room(process.env.AMS_OWNER_KEY))).catch(e=>{
 console.error('Runner berhenti. Periksa akses Owner, file rencana, koneksi dan lock.',/^Room HTTP \d+$/.test(e.message)?e.message:'');process.exitCode=1;
});
