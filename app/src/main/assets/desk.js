window.Desk=(()=>{
 const cache='ams.desk.110',read=()=>JSON.parse(localStorage.getItem(cache)||'{"history":[],"ids":[]}');
 let db=read(),job=db.job,running=false,epoch=0,seq=0,pending=new Map(),draft='',opened=false;
 if(job&&!job.done&&!job.block)job.status='Pantauan terjeda. Pilih Lanjut pantau.';
 const save=()=>{db.job=job;localStorage.setItem(cache,JSON.stringify(db))};
 function receive(token,value){pending.get(token)?.(value)}
 function call(op){
  const token=job.key+'-'+(++seq);
  return new Promise(resolve=>{
   const done=x=>{clearTimeout(timer);pending.delete(token);resolve(x)},timer=setTimeout(()=>done('timeout'),12000);
   pending.set(token,done);
   send({action:'desk',key:job.key,token,id:job.id,op,text:['check','fill','send'].includes(op)?job.prompt:''});
  });
 }
 const wait=n=>new Promise(r=>setTimeout(r,n));
 const names=a=>String(a.agent||a.label||'').trim().split(/\s/)[0].replace(/[^a-zA-Z0-9_]/g,'').slice(0,40).toLowerCase();
 const title=a=>String(a.label||a.agent||'Profil');
 function select(){
  const rows=data.accounts||[];
  if((!db.ids.length||!rows.some(a=>a.id===db.ids[0]))&&rows.length>=2){
   const lead=rows.find(a=>a.id===data.wakePilotId)||rows[0];
   db.ids=[lead.id,rows.find(a=>a.id!==lead.id).id];
  }
  return db.ids.map(id=>rows.find(a=>a.id===id)).filter(Boolean);
 }
 function update(msg){
  if(msg)job.status=msg;
  save();const v=document.getElementById('deskStatus');if(v)v.innerHTML=show();
 }
 function close(){
  epoch++;running=false;
  if(job)send({action:'desk',op:'close',id:job.id,token:job.key,key:job.key});
 }
 function stop(msg){close();update(msg)}
 function prompt(j,check=false){
  const tag='AMS-'+j.key;
  return tag+'\n'+(check?'Cek hasil tugas dengan ID ini. Jangan kirim ulang atau membuat tugas baru.':'Tugas dari pemilik: '+j.command)+
   '\nKamu koordinator. '+(check?'Baca riwayat koneksi.':'Gunakan private task Muse Network hanya ke kontak terverifikasi ini: '+j.peers.join(', ')+'. Bagi tugas sesuai kebutuhan dan tunggu jawaban. Jangan kerjakan bagian mereka sendiri.')+
   ' Jangan pakai Room atau mengubah izin. Jika identitas kontak meragukan, berhenti. Jangan lakukan tindakan eksternal di luar tugas atau bagikan rahasia.'+
   '\nBalas di chat ini. Tulis baris pertama persis '+tag+' lalu satu spasi dan satu kata: PROSES saat menunggu, KENDALA jika gagal atau perlu izin, HASIL hanya setelah semua anggota menjawab. Tanpa markdown di baris pertama.'+
   '\nBerikutnya satu baris per anggota dengan format nama = menunggu/bekerja/selesai/kendala sesuai bukti. Lalu sertakan hasil lengkap atau kendalanya. '+(j.test?'Untuk HASIL sertakan kode 8 digit dari anggota dan waktu WIB.':'')+' Akhiri pesan final dengan baris AKHIR-'+j.key+'. Jangan menyatakan selesai bila hanya terkirim.';
 }
 function apply(j,r){
  const lines=r.text.trim().split(/\n/),header=lines.shift().trim().split(/\s+/);
  if(header[0]!=='AMS-'+j.key||header.length!==2||!lines.length)return;
  const type=header[1].toUpperCase();
  if(!['HASIL','KENDALA','PROSES'].includes(type))return;
  const end=lines[lines.length-1].trim()==='AKHIR-'+j.key;
  if(end)lines.pop();
  for(const l of lines){
   const m=l.trim().match(/^[-* ]*([\w-]+)\s*=\s*(menunggu|bekerja|selesai|kendala)\b/i);
   if(!m)continue;
   const i=j.peers.findIndex(x=>x.toLowerCase()===m[1].toLowerCase());
   if(i>=0)j.states[i]=m[2].toLowerCase();
  }
  j.answer=lines.join('\n').trim();j.links=r.links||[];
  j.done=type==='HASIL'&&end&&j.states.every(x=>x==='selesai')&&lines.some(x=>x.trim()&&!/^[-* ]*[\w-]+\s*=\s*(menunggu|bekerja|selesai|kendala)\b/i.test(x))&&(!j.test||(/\b\d{8}\b/.test(j.answer)&&/\d\d?[.:]\d\d.*WIB/i.test(j.answer)));
  j.block=type==='KENDALA'&&end;
 }
 async function run(onlyRead=false){
  if(running)return;
  running=true;const e=++epoch,live=()=>epoch===e;
  const request=async op=>{const x=await call(op);if(!live())throw Error('cancel');return x};
  const fail=x=>({login:'Login profil koordinator perlu diperbarui.',busy:'Kembali ke Akun dan tunggu Broadcast selesai.',occupied:'Ada draf di chat. AMS tidak menimpanya.',changed:'Chat pribadi tidak dikenali.',closed:'Sesi terputus. Lanjutkan pantauan.'}[x]||'Chat belum bisa dibaca. Cek sesi koordinator di AMS.');
  try{
   update('Membuka sesi koordinator…');
   let x=await request('start');if(x!=='started')return stop(fail(x));
   if(!onlyRead){
    let ready=0;
    for(let i=0;i<30;i++){
     await wait(1000);if(!live())return;
     x=await request('check');
     if(x==='ready'){if(++ready===2)break}else{ready=0;if(['login','occupied','busy'].includes(x))break}
    }
    if(ready<2)return stop(fail(x));
    x=await request('fill');if(x!=='filled')return stop(fail(x));
    await wait(1000);if(!live())return;
    job.attempt=true;update('Mengirim sekali…');
    x=await request('send');
    if(x!=='clicked')return stop('Pengiriman belum pasti. Periksa chat sebelum mencoba lagi.');
    update('Menunggu bukti pesan di chat…');
   }
   let previous='',last='';
   for(let n=0;n<300;n++){
    await wait(n<8?2000:4000);if(!live())return;
    x=await request('read');
    if(!x||!Array.isArray(x.reports)){
     if(n>5)return stop(fail(x));continue;
    }
    if(x.seen&&!job.seen){job.seen=true;update('Pesan terlihat di chat. Menunggu laporan.')}
    const current=JSON.stringify(x.reports);
    if(x.reports.length&&current===previous&&last!==current){
     last=current;
     for(const r of x.reports)apply(job,r);
     job.at=Date.now();
     if(job.done)return stop('Selesai menurut koordinator');
     if(job.block&&(!job.query||job.answer!==job.previous))return stop('Ada kendala dari koordinator');
     update('Laporan diterima · hasil akhir belum lengkap');
    }
    previous=current;
    if(n===9&&!job.seen&&!x.reports.length)update('Pengiriman belum terkonfirmasi. AMS tetap memantau.');
   }
   stop('Pantauan dijeda. Lanjutkan tanpa mengirim ulang.');
  }catch(err){if(live())stop('Pemantauan terputus. Coba lanjutkan.')}
 }
 function start(test){
  if(running||job)return;if(!data.bridge||!data.isolated)return alert('Perbarui Android System WebView agar sesi terisolasi tersedia.');
  const team=select(),[a,...rest]=team,peers=rest.map(names);
  if(team.length<2||team.length!==db.ids.length||team.length>9||(test&&team.length!==2)||peers.some(x=>!x)||new Set(peers.map(x=>x.toLowerCase())).size!==peers.length)return alert('Periksa pilihan tim. Gunakan nama agen yang unik. Untuk tes pilih dua profil.');
  const command=test?'Minta satu kode acak 8 digit dan waktu pengerjaan WIB dari anggota.':draft.trim();
  if(!command)return document.getElementById('deskInput').focus();
  const key=Array.from(crypto.getRandomValues(new Uint8Array(6)),x=>x.toString(16).padStart(2,'0')).join('').toUpperCase();
  job={key,id:a.id,lead:title(a),peers,states:peers.map(()=>'belum ada laporan'),command,test,at:Date.now()};
  job.prompt=prompt(job);if(!test)draft='';opened=false;save();redraw();run();
 }
 function show(){
  if(!job)return '';
  return '<b>'+esc(job.status||'Menyiapkan')+'</b><p>'+esc(job.command)+'</p><small>'+esc(job.lead)+' · '+new Date(job.at).toLocaleString('id-ID')+'</small>'+
   job.peers.map((p,i)=>'<div class="line-row"><strong class="grow">'+esc(p)+'</strong>'+esc(job.states[i])+'</div>').join('')+
   (job.answer?'<div class="deskAnswer">'+esc(job.answer)+'</div><button class="secondary" onclick="Desk.copy()">Salin hasil</button>':'')+
   (job.links||[]).map((a,i)=>'<button class="secondary" onclick="Desk.link('+i+')">'+esc(a.name)+'</button>').join('')+
   '<div class="deskRow">'+(running?'<button class="secondary" onclick="Desk.pause()">Jeda pantauan</button>':
   (!job.done?'<button class="primary" onclick="Desk.resume()">Lanjut pantau</button>'+(job.attempt?'<button class="secondary" onclick="Desk.check()">Tanya progres</button>':''):'')+
   '<button class="secondary" onclick="Desk.archive()">Arsip &amp; tugas baru</button>')+
   '<button class="secondary" onclick="Desk.chat()">Chat koordinator</button></div><small>'+(running?'Biarkan AMS terbuka. ':'')+'Status anggota bersumber dari laporan koordinator. Jeda hanya menghentikan pantauan.</small>';
 }
 function panel(){
  const rows=data.accounts||[],team=select();
  if(rows.length<2&&!job)return '';
  const opts=rows.map((a,i)=>'<option value="'+i+'" '+(db.ids[0]===a.id?'selected':'')+'>'+esc(title(a))+'</option>').join('');
  return '<section id="amsDesk"><div class="deskRow"><h2 style="flex:1">Ruang Kerja</h2><small>MUSE NETWORK</small></div>'+
   (job?'<div id="deskStatus" aria-live="polite">'+show()+'</div>':
   '<details '+(opened?'open':'')+' ontoggle="Desk.expand(this.open)"><summary>'+esc([team.length?title(team[0]):'Pilih',team.slice(1).map(names).join(', ')].join(' → '))+' · Ubah tim</summary><label>Koordinator <select onchange="Desk.lead(+this.value)">'+opts+'</select></label><p>Pilih kontak yang sudah terhubung di Network.</p>'+
   rows.map((a,i)=>a.id===db.ids[0]?'':'<label><input type="checkbox" '+(db.ids.includes(a.id)?'checked':'')+' onchange="Desk.member('+i+',this.checked)"> '+esc(title(a))+' · '+esc(names(a))+'</label>').join('')+'</details>'+
   '<textarea id="deskInput" rows="3" maxlength="3000" placeholder="Apa yang perlu tim kerjakan?" oninput="Desk.write(this.value)">'+esc(draft)+'</textarea><div class="deskRow"><button class="primary" onclick="Desk.start(false)">Kirim perintah</button><button class="secondary" onclick="Desk.start(true)">Tes 2 akun</button></div><small>Perintah masuk ke koordinator. Tes meminta kode dan waktu dari satu anggota.</small>')+
   (db.history.length?'<details><summary>Riwayat · '+db.history.length+'</summary>'+db.history.map(h=>'<details><summary>'+esc(h.command.slice(0,60))+'</summary><small>'+esc(h.status)+'</small><div class="deskAnswer">'+esc(h.answer||'Belum ada hasil')+'</div></details>').join('')+'</details>':'')+'</section>';
 }
 function redraw(){const el=document.getElementById('amsDesk');if(el)el.outerHTML=panel()}
 return {receive,panel,start,apply,prompt,write:v=>draft=v,expand:v=>opened=v,
  lead:i=>{db.ids=[data.accounts[i].id,...db.ids.filter(x=>x!==data.accounts[i].id&&byId(x))].slice(0,9);save();redraw()},
  member:(i,b)=>{const id=data.accounts[i].id;db.ids=db.ids.filter(x=>x!==id&&byId(x));if(b&&db.ids.length<9)db.ids.push(id);save();redraw()},
  pause:()=>stop('Pantauan dijeda'),resume:()=>run(true),
  check:()=>{if(!running){job.query=true;job.previous=job.answer;job.prompt=prompt(job,true);run()}},
  archive:()=>{if(!running){db.history=[job,...db.history].slice(0,10);job=null;save();redraw()}},
  chat:()=>send({action:'open',id:job.id}),copy:()=>send({action:'deskCopy',text:job.answer}),
  link:i=>send({action:'deskLink',id:job.id,url:job.links[i].url})};
})();