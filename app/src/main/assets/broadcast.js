'use strict';
window.Cast=(()=>{
 let selected=new Set(),draft='',date='',timer,working=false,state={},warning='';
 const labels={queued:'Antre',sending:'Menyiapkan',pending:'Memeriksa',success:'Terlihat di chat',timeout:'Belum pasti',failed:'Gagal sebelum kirim',cancelled:'Dibatalkan'};
 const when=t=>new Date(t).toLocaleString('id-ID');
 const button=(id,label)=>'<button type="button" class="primary" data-cast="'+id+'">'+label+'</button>';
 const rows=items=>items.map(r=>'<div class="line-row"><div class="grow"><b>'+esc(r.name)+'</b> · '+esc(labels[r.status])+'<br><small>'+esc(r.reason)+(r.ms?' · '+Math.ceil(r.ms/1000)+' dtk':'')+'</small></div></div>').join('');
 function report(){
  if(tab!=='broadcast'||!$('#castReport'))return;
  const {items=[],active,occupied,stop,paused,due,history=[]}=state;
  const count=s=>items.filter(r=>r.status===s).length;
  const done=items.length-count('queued')-count('pending')-count('sending');
  $('#castReport').innerHTML=(warning?'<p role="alert">'+esc(warning)+'</p>':'')+(occupied?'<p>Menunggu antrean undangan selesai.</p>':'')+
   (items.length?'<section class="card"><h2>'+(active?(stop?'Menghentikan':paused?'Dijeda':due>Date.now()?'Dijadwalkan':'Berjalan'):'Hasil terakhir')+' · '+done+'/'+items.length+'</h2><small>'+esc(when(due))+'</small><progress style="width:100%" max="'+items.length+'" value="'+done+'"></progress><p>'+count('success')+' terlihat di chat · '+count('failed')+' gagal · '+count('timeout')+' belum pasti · '+count('cancelled')+' batal</p>'+
   (active?(stop?'':button(paused?'Resume':'Pause',paused?'Lanjutkan':'Jeda')+button('Stop','Hentikan')+'<p>Kontrol berlaku setelah akun berjalan selesai.</p>'):((count('failed')?button('Retry','Ulangi '+count('failed')+' yang gagal'):'')+button('Clear','Hapus riwayat')))+rows(items)+'</section>':'')+
   history.map(h=>'<details class="card"><summary>'+esc(when(h.at))+' · '+h.items.length+' akun</summary>'+rows(h.items)+'</details>').join('');
  $('#castStart').disabled=!!(active||occupied||working);
 }
 async function act(action,args={}){
  if(working)return;
  working=true;clearTimeout(timer);
  try{
   state=await window.TeamUI.api('cast'+action,args);
   if(action==='Start'){draft=date='';selected.clear();if(tab==='broadcast')layout()}
   if(action!=='Status')warning='';
  }catch(e){warning=e.message}
  finally{working=false;report();if(tab==='broadcast'&&(state.active||state.occupied))timer=setTimeout(()=>act('Status'),3000)}
 }
 function layout(){
  const accounts=data.accounts||[];
  selected=new Set(accounts.filter(a=>selected.has(a.id)).map(a=>a.id));
  $('#content').innerHTML='<div id="cast"><button class="primary" data-action="tab" data-tab="accounts">‹ Akun</button><h1>Broadcast Muse</h1><p>Satu pesan pribadi per profil yang sudah login. Status terlihat di chat belum memastikan Muse membalas.</p><div id="castReport"></div><section class="card"><h2>Pesan baru</h2><textarea rows="4" maxlength="4000" placeholder="Tulis pesan untuk Muse">'+esc(draft)+'</textarea><label>Jadwal lokal · kosongkan untuk sekarang<input type="datetime-local" value="'+esc(date)+'"></label><small>Maksimal 24 jam. Android bisa menunda saat hemat daya. '+esc(data.notificationStatus)+'</small><p>'+button('All','Pilih semua')+button('None','Kosongkan')+'</p>'+
   accounts.map(a=>'<label class="line-row"><input type="checkbox" value="'+esc(a.id)+'" '+(selected.has(a.id)?'checked':'')+'>'+esc(window.Desk?.alias?.(a)||a.label)+' · '+(a.cookie?'cookie tersedia, login dicek saat proses':'periksa login')+'</label>').join('')+
   '<button class="primary" id="castStart" data-cast="Start" disabled>Kirim / jadwalkan</button><p>Isi disimpan di HP selama antrean aktif atau masih ada yang gagal. Hapus riwayat untuk membersihkannya.</p></section></div>';
  const box=$('#cast');
  box.oninput=e=>{
   const t=e.target;
   if(t.type==='checkbox')selected[t.checked?'add':'delete'](t.value);
   else if(t.type==='datetime-local')date=t.value;
   else draft=t.value;
  };
  box.onclick=e=>{
   const k=e.target.dataset.cast;if(!k||working)return;
   if(k==='All'||k==='None'){selected=new Set(k==='All'?accounts.map(a=>a.id):[]);layout();report();return}
   if(k==='Start'){
    const due=date?Date.parse(date):0;
    if(!selected.size||!draft.trim()||date&&(!due||due<Date.now()||due>Date.now()+86400000)){warning='Isi pesan, pilih akun, dan cek jadwal 24 jam ke depan.';report();return}
    if(!window.confirm((date?'Jadwalkan '+when(due):'Kirim sekarang')+' ke '+selected.size+' akun?'))return;
    act(k,{ids:[...selected],text:draft.trim(),due});return;
   }
   if(['Stop','Clear','Retry'].includes(k)&&!window.confirm(e.target.textContent+'?'))return;
   act(k);
  };
 }
 return {draw(){layout();report();act('Status')}};
})();
window.StudioPalette=(()=>{
 const colors={Krim:['#faf4df','#f6b531'],Mint:['#e6f5ef','#80d9ba'],Lavender:['#f2ecff','#ceb5ff'],Langit:['#eaf4ff','#98cfff'],Persik:['#fff0e7','#ffb18c']};
 function apply(name){
  const [bg,accent]=colors[name]||colors.Krim;
  document.documentElement.style.setProperty('--bg',bg);
  document.documentElement.style.setProperty('--studioAccent',accent);
  localStorage.setItem('studioTheme',name);
 }
 apply(localStorage.getItem('studioTheme')||'Krim');
 return {options:()=>Object.keys(colors).map(n=>'<option '+(localStorage.getItem('studioTheme')===n?'selected':'')+'>'+n+'</option>').join(''),apply};
})();
