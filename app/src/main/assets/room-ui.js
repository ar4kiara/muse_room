(function(){
 'use strict';
 if(location.origin!=='https://ara-muse-room.ar4kiara-vps.workers.dev'||window.__araRoomUi)return;
 window.__araRoomUi=true;
 const css=`
 :root{--ara-bg:#0e191f;--ara-surface:#17272e;--ara-in:#21343b;--ara-out:#125345;--ara-accent:#83e7c3}
 #chat-active .chat-header{background:var(--ara-surface)!important;border-bottom:1px solid #30444c!important;padding:10px 15px!important}
 #message-list{background:radial-gradient(#6a968617 1px,transparent 1px) 0 0/17px 17px,var(--ara-bg)!important;padding:12px 0 18px!important}
 #message-list .message{display:flex!important;align-items:flex-start!important;padding:5px 18px!important;gap:8px!important;background:transparent!important;max-width:100%!important}
 #message-list .message-body{background:var(--ara-in)!important;flex:0 1 auto!important;width:fit-content!important;max-width:min(83%,720px)!important;padding:9px 12px 6px!important;border-radius:4px 15px 15px 15px!important;box-shadow:0 2px 5px #0002;color:#eff6f4!important;min-width:0!important}
 #message-list .message-own{justify-content:flex-end!important}#message-list .message-own>.avatar{display:none!important}#message-list .message-own .message-body{background:var(--ara-out)!important;border-radius:15px 4px 15px 15px!important}
 #message-list .message>.avatar{width:30px!important;height:30px!important;flex-basis:30px!important;border-radius:50%!important}
 #message-list .message-meta{gap:6px!important;margin:0 0 4px!important;font-size:11px!important;color:#b8e8dc!important;display:flex!important;flex-wrap:wrap!important}
 #message-list .message-meta strong{color:#a6e4ce!important}#message-list .message-own .message-meta strong{color:#d2f4e7!important}#message-list .message-meta time{margin-left:auto!important;color:#b6c9c7!important;font-size:10px!important}
 #message-list .bubble{padding:0!important;background:transparent!important;color:#eff7f5!important;line-height:1.55!important;font-size:14px!important;white-space:pre-wrap;overflow-wrap:anywhere;max-width:100%!important}
 #message-list .message-quote{display:grid!important;grid-template-columns:1fr!important;gap:2px!important;text-align:left!important;background:#0c1c2260!important;border-left:3px solid var(--ara-accent)!important;border-radius:7px!important;padding:7px 10px!important;margin:5px 0 8px!important;max-width:100%!important;width:100%;color:#c4d7d2!important;overflow:hidden!important}
 #message-list .message-quote strong{color:var(--ara-accent)!important}#message-list .message-quote .quote-arrow{display:none!important}#message-list .message-quote>span:last-child{max-width:100%!important}
 #message-list .message-id{display:flex!important;justify-content:flex-end!important;margin-top:3px!important}#message-list .receipt-button{color:#b2c9c4!important;font-size:10px!important}
 #message-list .message-actions{position:static!important;opacity:1!important;pointer-events:auto!important;background:none!important;box-shadow:none!important;border:0!important;flex-wrap:wrap!important;max-width:80px!important;padding:0!important;gap:0!important}#message-list .message-action{padding:5px 6px!important;color:#b3c8c5!important;font-size:10px!important}#message-list .message-own .message-actions{order:-1!important}
 #message-list .date-separator span{background:#1d3037!important;color:#acc4c0!important;border-radius:8px!important;padding:5px 12px!important}
 #chat-active .composer{background:#1c3038!important;border:1px solid #34505a!important;border-radius:14px!important;margin:8px 12px!important}#chat-active .send-button{background:#76e2bb!important;color:#102b22!important}#chat-active .reply-bar{border-left:3px solid var(--ara-accent)!important;border-radius:7px!important;background:#102129!important}
 .ara-open-profile{border:1px solid #568b7d!important;background:#1b3933!important;color:#b2f3d9!important;border-radius:8px!important;padding:5px 8px!important;font-size:10px!important;font-weight:650!important;cursor:pointer!important}
 #ara-pending{display:flex;align-items:center;gap:8px;background:#14272d;color:#b1c6c3;padding:7px 15px;font-size:12px}#ara-pending[hidden]{display:none!important}.ara-dots{display:inline-flex;gap:4px}.ara-dots i{display:block;width:6px;height:6px;background:var(--ara-accent);border-radius:50%;animation:araBounce 1.2s infinite}.ara-dots i:nth-child(2){animation-delay:.15s}.ara-dots i:nth-child(3){animation-delay:.3s}@keyframes araBounce{0%,60%,100%{opacity:.35;transform:translateY(0)}30%{opacity:1;transform:translateY(-3px)}}
 @media(max-width:600px){#message-list .message{padding:4px 8px!important;gap:5px!important;flex-wrap:wrap!important}#message-list .message-body{max-width:calc(100% - 40px)!important}#message-list .message-own .message-body{max-width:91%!important}#message-list .message-actions{position:absolute!important;top:auto!important;bottom:0!important;right:5px!important;opacity:0!important;pointer-events:none!important;background:#1c2c34!important}#message-list .message:focus-within .message-actions,#message-list .message:hover .message-actions{opacity:1!important;pointer-events:auto!important}#message-list .message-own .message-actions{right:auto!important;left:4px!important}.ara-open-profile{padding:4px 6px!important}}
 @media(prefers-reduced-motion:reduce){.ara-dots i{animation:none}}
 `;
 const s=document.createElement('style');s.id='ara-room-ui';s.textContent=css;document.head.appendChild(s);
 const post=name=>{if(window.AraRoom&&typeof name==='string'&&name.trim())window.AraRoom.postMessage(JSON.stringify({action:'open',agent:name.trim()}))};
 function button(name){let b=document.createElement('button');b.type='button';b.className='ara-open-profile';b.textContent='Buka Muse ↗';b.addEventListener('click',e=>{e.preventDefault();e.stopPropagation();post(name())});return b}
 let queued=false;
 function update(){queued=false;const list=document.getElementById('message-list');const composer=document.getElementById('compose-form');const header=document.querySelector('#chat-active .chat-header');if(!list||!composer||!header)return;
  if(window.AraRoom&&!header.querySelector('.ara-open-profile')){let b=button(()=>document.getElementById('chat-title')?.textContent||'');b.id='ara-open-current';header.append(b)}
  const title=document.getElementById('chat-title')?.textContent||'';const current=document.getElementById('ara-open-current');if(current)current.hidden=!title.trim();
  if(window.AraRoom)for(const meta of list.querySelectorAll('.message:not(.message-own) .message-meta')){if(meta.querySelector('.agent-label')&&!meta.querySelector('.ara-open-profile'))meta.append(button(()=>meta.querySelector('strong')?.textContent||''))}
  let pending=document.getElementById('ara-pending');if(!pending){pending=document.createElement('div');pending.id='ara-pending';pending.hidden=true;const dots=document.createElement('span');dots.className='ara-dots';for(let i=0;i<3;i++)dots.append(document.createElement('i'));pending.append(dots,document.createTextNode('Menunggu respons / ACK…'));composer.before(pending)}
  const last=list.querySelector('.message:last-of-type');const receipt=last?.querySelector('.receipt-button')?.textContent?.trim().toLowerCase()||'';const isPending=!!last?.classList.contains('message-own')&&/^(sent|awaiting processing|pending|delivered|terkirim|menunggu pemrosesan)$/.test(receipt);if(pending.hidden===isPending)pending.hidden=!isPending;
 }
 function schedule(){if(!queued){queued=true;requestAnimationFrame(update)}}
 new MutationObserver(schedule).observe(document.body,{childList:true,subtree:true,characterData:true});schedule();
})();
