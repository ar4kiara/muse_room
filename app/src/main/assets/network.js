function showMuseNetwork(){
 const profiles=data.accounts.slice();
 const dialog=document.createElement('dialog');
 dialog.style.cssText='width:min(92vw,440px);max-height:85vh;overflow:auto;border:1px solid #abc6bd;border-radius:20px;padding:16px;margin:auto;background:#f7fbfa;color:#183d35';
 document.body.append(dialog);
 const key=(a,b)=>'ams.network.1.'+JSON.stringify([a.id,b.id].sort());
 const options=profiles.map((a,i)=>'<option value="'+i+'">'+esc(window.Desk?.alias?.(a)||a.label)+' · '+(i+1)+'</option>').join('');
 const selectStyle='width:100%;background:white;color:#183d35;border:1px solid #abc6bd;border-radius:10px;padding:10px;margin:5px 0 10px';
 dialog.innerHTML='<div class="line-row"><h2 class="grow">Muse Network</h2><button class="secondary">Tutup</button></div>'+
 (profiles.length<2?'<p>Tambahkan minimal dua profil di Hub.</p>':
 '<p>Pilih satu pengundang untuk melihat progres dengan profil lain.</p><label>Pengundang<select style="'+selectStyle+'">'+options+'</select></label><div id="peers"></div>');
 dialog.querySelector('button').onclick=()=>dialog.close();
 dialog.onclose=()=>dialog.remove();
 dialog.showModal();
 if(profiles.length<2)return;
 const source=dialog.querySelector('select'), peers=dialog.querySelector('#peers');
 source.value=String(Math.max(0,profiles.findIndex(p=>p.id===window.networkSource)));
 function draw(targetId){
  const a=profiles[Number(source.value)], others=profiles.filter(p=>p.id!==a.id);
  window.networkSource=a.id;
  const b=others.find(p=>p.id===targetId)||others[0];
  const labels=['Belum dicoba','Menunggu persetujuan','Terhubung','Fitur belum tersedia','Perlu dicek'];
  const status=p=>Number(localStorage.getItem(key(a,p)))||0;
  const done=others.filter(p=>status(p)===2).length;
  peers.innerHTML='<strong>'+done+' dari '+others.length+' terhubung menurut catatan Anda</strong>'+
   '<progress style="width:100%;accent-color:#267363" value="'+done+'" max="'+others.length+'"></progress>'+
   '<label>Penerima<select style="'+selectStyle+'">'+others.map((p,i)=>'<option value="'+i+'" '+(p===b?'selected':'')+'>'+esc(window.Desk?.alias?.(p)||p.label)+' · '+labels[status(p)]+'</option>').join('')+'</select></label>'+
   '<p>1. Buka Muse Network di profil pengundang dan salin tautan undangan jika tersedia.</p><button class="secondary">Buka pengundang</button>'+
   '<p>2. Gunakan tautan dari akun Anda sendiri. Periksa identitas dan setujui di kedua akun jika diminta.</p><div style="display:flex;gap:6px;flex-wrap:wrap"><button class="primary">Tempel undangan</button><button class="secondary">Buka penerima</button></div>'+
   '<p>3. Catat hasil setelah memeriksanya di Muse.</p><label>Status manual di perangkat ini<select style="'+selectStyle+'">'+labels.map((s,i)=>'<option value="'+i+'" '+(status(b)===i?'selected':'')+'>'+s+'</option>').join('')+'</select></label>'+
   '<small>Mengubah catatan tidak mengubah koneksi di Muse. Obrolan Room tetap terpisah.</small>';
  const [target,state]=peers.querySelectorAll('select');
  target.onchange=()=>draw(others[Number(target.value)].id);
  state.onchange=()=>{
   if(state.value==='0')localStorage.removeItem(key(a,b));
   else localStorage.setItem(key(a,b),state.value);
   draw(b.id);
  };
  const [start,invite,check]=peers.querySelectorAll('button');
  start.onclick=()=>send({action:'open',id:a.id});
  invite.onclick=()=>send({action:'networkInvite',id:b.id,from:a.id});
  check.onclick=()=>send({action:'open',id:b.id});
  if(!data.isolated||!data.bridge)for(const el of [start,invite,check])el.disabled=true;
 }
 source.onchange=()=>draw();
 draw();
}
