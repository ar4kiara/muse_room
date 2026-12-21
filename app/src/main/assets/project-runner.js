'use strict';
// Each iteration is initiated by the Android service. No dashboard or JS timer.
(()=>{
 let pending,seq=0;
 const emit=value=>window.ProjectBridge.postMessage(JSON.stringify(value));
 window.projectResponse=(id,err,value)=>{
  if(!pending||id!==pending.id)return;
  const p=pending;pending=null;
  err?p.reject(Error(err)):p.resolve(value);
 };
 window.runProject=async(token,project,quota)=>{
  const api=(op,args)=>new Promise((resolve,reject)=>{
   const id=++seq;
   pending={resolve,reject,id};
   emit({token,id,op,...args,project});
  });
  try{
   await AMSProjects.step(project,api,()=>{},agent=>quota[agent]??-1);
   emit({token,op:'finish',project});
  }catch(e){emit({token,op:'finish',project,error:String(e.message||e).slice(0,140)})}
 };
 window.projectReady=true;
})();
