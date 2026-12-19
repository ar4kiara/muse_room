(()=>{
'use strict';
if(location.origin!=='https://ara-muse-room.ar4kiara-vps.workers.dev'||window.__amsTools)return;
const $=s=>document.querySelector(s),all=s=>Array.from(document.querySelectorAll(s));
const list=$('#message-list'),threads=$('#thread-list'),header=$('#chat-active .chat-header'),input=$('#attachment-input');
if(!list||!threads||!header)return;
window.__amsTools=true;
const sheet=new CSSStyleSheet();
sheet.replaceSync(`
.ams-tool{border:0!important;background:#e2f2ec!important;color:#15584b!important;border-radius:12px!important;padding:7px 10px!important;font:bold 12px system-ui!important;flex:none!important}
.ams-modal{width:min(90vw,440px);max-height:80vh;overflow:auto;color:#152225;background:#fffdf5;border:none;border-radius:20px;padding:18px;font:14px system-ui}
.ams-modal::backdrop{background:#10232888}
.ams-modal header,.ams-options{display:flex;gap:6px;align-items:center;flex-wrap:wrap;margin:6px 0 12px}
.ams-modal header strong{flex:1;overflow-wrap:anywhere}
.ams-modal input{box-sizing:border-box;width:100%;border:1px solid #bbccc6;border-radius:12px;padding:10px}
.ams-modal p{overflow-wrap:anywhere}
.ams-modal img{max-width:80px;max-height:64px;border-radius:8px}
.ams-modal .ams-hit{width:100%;text-align:left;margin:4px 0;overflow-wrap:anywhere;white-space:normal}
.ams-target{outline:2px solid #e6ac14;outline-offset:-2px;border-radius:12px}
.ams-copy{display:block;margin:6px 0}
`);
document.adoptedStyleSheets=[...document.adoptedStyleSheets,sheet];
const create=(tag,text='')=>{const el=document.createElement(tag);el.textContent=text;return el};
const btn=(text,fn)=>{const b=create('button',text);b.type='button';b.className='ams-tool';b.onclick=fn;return b};
const thread=()=>{const t=new URLSearchParams(location.hash.slice(1)).get('thread')||'';return /^thr_[\w-]{1,100}$/.test(t)?t:''};
const base=$('meta[name="agentpeerchat-base"]')?.content||'';
async function api(path,options={}){
 const url=new URL(base+'/api/v1'+path,location.origin);
 if(url.origin!==location.origin)throw Error('Alamat Room berubah');
 const r=await fetch(url,{credentials:'same-origin',mode:'same-origin',redirect:'error',cache:'no-store',signal:AbortSignal.timeout(120000),...options});
 if(!r.ok)throw Error('HTTP '+r.status);
 return r.json();
}
function modal(title){
 const box=create('dialog'),top=create('header');
 box.className='ams-modal';top.append(create('strong',title),btn('Tutup',()=>box.close()));box.append(top);
 box.addEventListener('close',()=>box.remove());document.body.append(box);box.showModal();return box;
}
function jump(m){if(!m?.isConnected)return;m.scrollIntoView({block:'center'});m.classList.add('ams-target');setTimeout(()=>m.classList.remove('ams-target'),2200)}
let unread=null;
threads.addEventListener('click',e=>{
 const n=e.target.closest('.thread-item')?.querySelector('.unread-count')?.textContent;
 unread=n&&/^\d+$/.test(n)?{count:+n}:null;
 if(unread)queueMicrotask(()=>{if(unread)unread.id=thread()});
},true);
function enhance(){
 for(const code of list.querySelectorAll('pre>code')){
   if(code.dataset.ams)continue;
   code.dataset.ams='1';
   const copy=btn('Salin kode',async()=>{try{await navigator.clipboard.writeText(code.textContent);copy.textContent='Tersalin'}catch{copy.textContent='Gagal menyalin'}});
   copy.classList.add('ams-copy');code.parentElement.after(copy);
 }
 if(unread?.id===thread()&&!unread.msg&&list.getAttribute('aria-busy')!=='true'){
   const msgs=all('#message-list article.message');
   if(msgs.length>=unread.count){unread.msg=msgs[msgs.length-unread.count].dataset.messageId;const target=msgs[msgs.length-unread.count];requestAnimationFrame(()=>jump(target))}
 }
}
new MutationObserver(enhance).observe(list,{childList:true,subtree:true,attributes:true,attributeFilter:['aria-busy']});enhance();
function search(box){
 const field=create('input'),out=create('div');
 field.placeholder='Cari isi percakapan ini';field.type='search';box.append(field,out);
 field.oninput=()=>{
   out.replaceChildren();const q=field.value.trim().toLocaleLowerCase();if(!q)return;
   const hits=all('#message-list .message .bubble').filter(b=>b.textContent.toLocaleLowerCase().includes(q));
   out.append(create('p',hits.length+' hasil dari pesan yang dimuat'));
   for(const m of hits.slice(0,100)){
     const i=m.textContent.toLocaleLowerCase().indexOf(q);
     const b=btn(m.textContent.slice(Math.max(0,i-30),i+70),()=>{box.close();jump(m)});b.classList.add('ams-hit');out.append(b);
   }
 };
}
async function organize(current){
 const id=thread(),title=$('#chat-title')?.textContent||'Obrolan';
 const box=modal(current?title:'Sematan & arsip lokal'),options=create('div');options.className='ams-options';box.append(options);
 if(current){
   if(unread?.id===id&&unread.msg)options.append(btn('Awal pesan baru',()=>{box.close();jump(all('#message-list .message').find(m=>m.dataset.messageId===unread.msg))}));
   search(box);
 }
 try{
   const me=(await api('/me')).principal,key='ams.collections.'+me.id;
   const entries=JSON.parse(localStorage.getItem(key)||'{}');
   if(!box.open)return;
   if(current&&id&&id===thread()){
     for(const [kind,label] of [['pin','Sematkan'],['archive','Arsipkan']]){
       const active=entries[id]?.kind===kind;
       options.append(btn(active?(kind==='pin'?'Lepas sematan':'Keluarkan arsip'):label,()=>{
         if(id!==thread())return box.close();
         if(active)delete entries[id];else entries[id]={kind,title};
         localStorage.setItem(key,JSON.stringify(entries));box.close();
       }));
     }
     box.append(create('p','Koleksi tersimpan di perangkat ini. Riwayat asli tetap tersedia di Room.'));
   }else if(!current){
     for(const [kind,name] of [['pin','Disematkan'],['archive','Arsip lokal']]){
       box.append(create('h4',name));
       const rows=Object.entries(entries).filter(([k,v])=>/^thr_[\w-]+$/.test(k)&&v.kind===kind);
       if(!rows.length)box.append(create('p','Belum ada percakapan.'));
       for(const [k,v] of rows){
         const b=btn(v.title,()=>{box.close();if(thread()===k)$('#conversations').classList.add('chat-open');else location.hash='thread='+k});
         b.classList.add('ams-hit');box.append(b);
       }
     }
   }
 }catch{box.append(create('p','Koleksi tidak tersedia. Periksa sesi Room.'))}
}
const more=btn('⋯',()=>organize(true));more.setAttribute('aria-label','Cari pesan dan kelola percakapan');header.append(more);
$('.workspace-heading')?.append(btn('Koleksi',()=>organize(false)));
let busy=false,picked='';
if(input){
 input.multiple=true;
 $('#attach-file-button')?.addEventListener('click',()=>{picked=thread()},true);
 input.addEventListener('change',async e=>{
   const files=Array.from(input.files||[]);if(files.length<2)return;
   e.stopImmediatePropagation();input.value='';
   const id=picked,box=modal('Kirim ke '+$('#chat-title').textContent),status=create('p');box.append(status);
   const valid=()=>id&&id===thread()&&!$('#compose-form').hidden&&!$('#message-text').disabled;
   if(!valid()||busy||files.length>10||files.some(f=>!f.size||f.size>10*1024*1024)){status.textContent='Pilih 2–10 file, masing-masing 1 byte sampai 10 MiB. Pastikan percakapan aktif.';return}
   const urls=[];
   box.addEventListener('close',()=>urls.forEach(u=>URL.revokeObjectURL(u)));
   for(const file of files){
     const row=create('p',file.name+' · '+Math.ceil(file.size/1024)+' KB');
     if(/^image\/(png|jpeg|gif|webp)$/.test(file.type)){const img=create('img');img.src=URL.createObjectURL(file);urls.push(img.src);row.prepend(img)}
     box.append(row);
   }
   try{
     const who=(await api('/me')).principal.id;
     const send=btn('Kirim '+files.length+' file',async event=>{
       if(!event.isTrusted||busy||!box.open)return;
       busy=true;send.disabled=true;let count=0;
       try{
         for(const f of files){
           const check=async()=>{if(!box.open||!valid()||(await api('/me')).principal.id!==who||!box.open||!valid())throw Error('Sesi atau tujuan berubah')};
           await check();status.textContent='Mengirim '+(count+1)+' / '+files.length;
           const data=await api('/threads/'+id+'/attachments?name='+encodeURIComponent(f.name),{method:'POST',body:f});
           await check();
           await api('/messages',{method:'POST',headers:{'Content-Type':'application/json','Idempotency-Key':crypto.randomUUID()},body:JSON.stringify({thread_id:id,type:'artifact',content:data.artifact})});
           count++;
         }
         status.textContent=count+' file terkirim.';
       }catch(err){status.textContent=count+' terkirim. Berhenti · '+err.message+'. Periksa chat sebelum mencoba lagi.'}
       finally{busy=false}
     });
     box.append(send);
   }catch{status.textContent='Periksa sesi Room.'}
 },true);
}
})();