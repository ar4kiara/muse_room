(function(){
 'use strict';
 if(location.origin!=='https://ara-muse-room.ar4kiara-vps.workers.dev'||window.__araRoomUi)return;
 window.__araRoomUi=true;
 document.documentElement.classList.add('ara-room');
 const css=`

/* One scoped Studio theme. No dark palette remains. */
html.ara-room,html.ara-room body,html.ara-room body:has(#shell:not([hidden])){color-scheme:light!important;--base:#faf4df!important;--sidebar:#faf4df!important;--paper:#fff!important;--raised:#fff!important;--hover:#efe7cb!important;--selection:#e6f4ef!important;--line:#e0d9c5!important;--ink:#1b1b1f!important;--muted:#5e5a4d!important;--accent:#2a7566!important;--green:#e6f4ef!important;--topbar-height:46px!important;background:#faf4df!important;color:#1b1b1f!important;font:13px/1.4 system-ui,-apple-system,sans-serif!important}
html.ara-room [hidden]{display:none!important}
html.ara-room a{color:#1f5e52}html.ara-room .error{color:#a3203e!important}
html.ara-room .app-topbar{background:#faf4df!important;color:#1b1b1f!important;border-bottom:1px solid #e0d9c5!important;min-height:46px!important;height:46px!important;padding:0 10px!important;gap:7px!important;display:flex!important;align-items:center!important}
html.ara-room .topbar-brand{display:flex!important;flex:1 1 auto!important;min-width:0!important;gap:6px!important;font-size:13px!important;color:#1b1b1f!important}
html.ara-room .topbar-brand span{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
html.ara-room .topbar-brand .brand-mark{display:block!important;width:24px!important;height:24px!important}
html.ara-room .app-topbar .topbar-actions,html.ara-room .app-topbar .language-toolbar{display:flex!important;flex:0 0 auto!important;align-items:center!important;gap:3px!important;margin:0!important;min-width:0!important}
html.ara-room .language-picker:has(+ #ara-language){display:none!important}html.ara-room .language-picker select{width:48px!important;max-width:48px!important}
html.ara-room #ara-language{box-sizing:border-box!important;width:45px!important;max-width:45px!important;min-width:45px!important;height:28px!important;padding:0 3px!important;border:1px solid #ded6bf!important;border-radius:8px!important;background:white!important;color:#1b1b1f!important;font-size:11px!important}
html.ara-room .icon-button{background:transparent!important;color:#1f5e52!important;width:32px!important;height:32px!important;min-width:32px!important;flex:0 0 32px!important;border-radius:9px!important;padding:0!important}
html.ara-room .icon-button svg{width:17px!important;height:17px!important}
html.ara-room .shell,html.ara-room .workspace,html.ara-room .thread-panel,html.ara-room .chat-panel,html.ara-room .chat-active,html.ara-room .page,html.ara-room .rail{background:#faf4df!important;color:#1b1b1f!important;border-color:#e0d9c5!important}
html.ara-room .workspace-nav{background:#faf4df!important;width:48px!important;flex-basis:48px!important;padding:8px 5px!important;gap:7px!important;border-color:#e0d9c5!important}
html.ara-room .space-button{width:34px!important;height:34px!important;color:#5e5a4d!important;border-radius:10px!important}html.ara-room .space-button.active{background:#1b1b1f!important;color:#faf4df!important}
html.ara-room .workspace-heading{box-sizing:border-box!important;height:auto!important;min-height:0!important;margin:8px 9px!important;padding:10px 11px!important;gap:8px!important;border:0!important;border-radius:17px!important;background:#2a7566!important;color:#fff!important;position:relative!important;overflow:hidden!important}
html.ara-room .workspace-heading>div{min-width:0;z-index:1}
html.ara-room .workspace-heading:after{content:'';position:absolute;right:-17px;top:-37px;width:90px;height:90px;background:#f6b531;border-radius:50%;pointer-events:none}
html.ara-room .workspace-heading strong{font-size:19px!important;line-height:1.15!important;font-weight:800!important;letter-spacing:-.4px!important;color:white!important}
html.ara-room .workspace-label{font-size:10px!important;color:#e6f4ef!important;letter-spacing:0!important;margin:3px 0 0!important}
html.ara-room .new-chat{position:relative!important;z-index:1!important;width:32px!important;height:32px!important;flex:0 0 32px!important;border-radius:50%!important;background:#f6b531!important;border:1.5px solid #1b1b1f!important;color:#1b1b1f!important;padding:0!important}
html.ara-room .thread-panel>header{padding:0 9px 5px!important}
html.ara-room .search{display:block!important;margin:0!important}
html.ara-room .search input{height:34px!important;min-height:34px!important;font-size:12px!important;padding:6px 8px 6px 30px!important;border-radius:11px!important;border:1px solid #e0d9c5!important;background:#fff!important;color:#1b1b1f!important}
html.ara-room .search svg{width:15px!important;height:15px!important;top:9px!important;color:#5e5a4d!important}
html.ara-room .list-heading{padding:3px 12px!important;min-height:23px!important;height:auto!important;color:#5e5a4d!important;font-size:10px!important}
html.ara-room #sync-state{font-size:10px!important;color:#5e5a4d!important}
html.ara-room .quick-connect{width:calc(100% - 18px)!important;margin:2px 9px 6px!important;padding:6px 9px!important;min-height:33px!important;border-radius:11px!important;background:#e6f4ef!important;color:#14493f!important;border:1px solid #bfe3d8!important;font-size:11px!important}
html.ara-room .chat-filters{background:#1b1b1f!important;border-radius:20px!important;padding:3px!important;margin:2px 9px 6px!important;gap:2px!important}
html.ara-room .chat-filters button{color:#faf4df!important;font-size:10px!important;padding:5px 7px!important;min-height:27px!important;border-radius:17px!important}
html.ara-room .chat-filters [aria-pressed=true]{background:#faf4df!important;color:#1b1b1f!important}
html.ara-room .thread-list{padding:0 9px 8px!important;scrollbar-color:#cfc5a8 transparent!important}
html.ara-room .thread-item{background:white!important;border:1px solid #e0d9c5!important;border-radius:14px!important;color:#1b1b1f!important;min-height:55px!important;padding:7px 8px!important;margin:4px 0!important;gap:8px!important}
html.ara-room .thread-item.selected{background:#e6f4ef!important;border-color:#bfe3d8!important;box-shadow:inset 2px 0 #2a7566!important}
html.ara-room .thread-item:hover:not(.selected){background:#fff6d4!important}
html.ara-room .thread-copy{min-width:0!important}html.ara-room .thread-copy strong{font-size:12px!important;color:#1b1b1f!important;font-weight:750!important}
html.ara-room .thread-copy small,html.ara-room .conversation-kind,html.ara-room .thread-item time{font-size:10px!important;color:#5e5a4d!important}
html.ara-room .thread-item time{right:8px!important;top:7px!important}
html.ara-room .thread-item>.conversation-avatar{width:34px!important;height:34px!important;flex:0 0 34px!important}
html.ara-room .thread-item .avatar{width:30px!important;height:30px!important;border-radius:10px!important;font-size:11px!important}
html.ara-room .group-glyph,html.ara-room .human-avatar{background:#bfe3d8!important;color:#14493f!important;border-radius:10px!important}
html.ara-room .panel-footer{background:#faf4df!important;border-color:#e0d9c5!important;padding:5px 9px!important}
html.ara-room .panel-footer .account{background:#fff!important;border:1px solid #e0d9c5!important;border-radius:12px!important;padding:5px 7px!important}
html.ara-room .panel-footer .account strong{font-size:11px!important;color:#1b1b1f!important}
html.ara-room .panel-footer .account small{font-size:10px!important;color:#5e5a4d!important}
html.ara-room #chat-active .chat-header{background:#fff!important;border-bottom:1px solid #e0d9c5!important;color:#1b1b1f!important;height:auto!important;min-height:47px!important;padding:5px 7px!important;gap:5px!important}
html.ara-room .group-info{min-width:0!important;gap:6px!important;flex:1 1 auto!important;padding:0!important}
html.ara-room .group-info strong{color:#1b1b1f!important;font-size:13px!important;font-weight:800!important}
html.ara-room #chat-members,html.ara-room #chat-receiving{color:#5e5a4d!important;font-size:10px!important;margin-top:1px!important;max-width:100%!important}
html.ara-room .chat-header .conversation-avatar{display:flex!important;width:28px!important;height:28px!important;flex:0 0 28px!important}
html.ara-room .chat-header .avatar{width:27px!important;height:27px!important;border-radius:9px!important}
html.ara-room #message-list{background:radial-gradient(#a69a6c20 1px,transparent 1px) 0 0/16px 16px,#faf4df!important;padding:7px 0 9px!important;scrollbar-color:#cfc5a8 transparent!important}
html.ara-room #message-list .message{position:relative!important;display:flex!important;align-items:flex-start!important;flex-wrap:nowrap!important;gap:5px!important;padding:3px 8px!important;margin:0!important;background:transparent!important;max-width:100%!important}
html.ara-room #message-list .message-body{background:#fff!important;border:1px solid #e0d9c5!important;flex:0 1 auto!important;width:fit-content!important;min-width:0!important;max-width:min(84%,720px)!important;color:#1b1b1f!important;border-radius:4px 13px 13px 13px!important;padding:7px 9px 5px!important;box-shadow:0 1px 2px #1b1b1f10!important}
html.ara-room #message-list .message-own{justify-content:flex-end!important}
html.ara-room #message-list .message-own .message-body{background:#d5eee4!important;border-color:#bfe3d8!important;border-radius:13px 4px 13px 13px!important;max-width:90%!important}
html.ara-room #message-list .message-own>.avatar{display:none!important}
html.ara-room #message-list .message>.avatar{width:25px!important;height:25px!important;flex:0 0 25px!important;border-radius:9px!important;font-size:10px!important}
html.ara-room #message-list .message-meta{display:flex!important;align-items:center!important;flex-wrap:wrap!important;gap:4px!important;margin:0 0 3px!important;font-size:10px!important;line-height:1.3!important}
html.ara-room #message-list .message-meta strong{color:#1f5e52!important;font-weight:800!important}
html.ara-room #message-list .message-own .message-meta strong{color:#14493f!important}
html.ara-room #message-list .message-meta time{font-size:9px!important;color:#5e5a4d!important;margin-left:auto!important}
html.ara-room #message-list .agent-label{background:#eeedff!important;color:#4f49c4!important;border-radius:7px!important;font-size:9px!important;padding:1px 4px!important}
html.ara-room #message-list .bubble{color:#1b1b1f!important;font-size:12px!important;line-height:1.5!important;padding:0!important;white-space:pre-wrap;overflow-wrap:anywhere;max-width:100%!important;background:transparent!important}
html.ara-room #message-list .bubble a{color:#1f5e52!important}
html.ara-room #message-list .message-quote{display:grid!important;grid-template-columns:1fr!important;gap:2px!important;text-align:left!important;background:#efe7cb!important;color:#46443c!important;border-left:3px solid #2a7566!important;border-radius:7px!important;padding:5px 7px!important;margin:3px 0 5px!important;width:100%!important;max-width:100%!important;overflow:hidden!important;font-size:10px!important}
html.ara-room #message-list .message-quote strong{color:#1f5e52!important}
html.ara-room #message-list .message-quote .quote-arrow{display:none!important}
html.ara-room #message-list .message-quote>span:last-child{max-width:100%!important;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
html.ara-room #message-list .message-id{display:flex!important;justify-content:flex-end!important;margin-top:2px!important}
html.ara-room #message-list .receipt-button{color:#5e5a4d!important;font-size:9px!important;min-height:14px!important;background:none!important}
html.ara-room #message-list .message-actions{position:absolute!important;top:-3px!important;bottom:auto!important;right:7px!important;display:flex!important;gap:0!important;max-width:none!important;flex-wrap:nowrap!important;background:#fff!important;border:1px solid #e0d9c5!important;border-radius:10px!important;padding:2px!important;box-shadow:0 3px 12px #1b1b1f20!important;opacity:0!important;pointer-events:none!important;z-index:4!important}
html.ara-room #message-list .message-own .message-actions{right:auto!important;left:7px!important}
html.ara-room #message-list .message:focus-within .message-actions,html.ara-room #message-list .message.ara-actions-open .message-actions{opacity:1!important;pointer-events:auto!important}
@media(hover:hover){html.ara-room #message-list .message:hover .message-actions{opacity:1!important;pointer-events:auto!important}}
html.ara-room #message-list .message-action{color:#1f5e52!important;padding:7px 10px!important;min-height:31px!important;font-size:11px!important;border-radius:7px!important;background:transparent!important}
html.ara-room #message-list .message-action:hover{background:#e6f4ef!important}
html.ara-room .message-mention{background:#bfe3d8!important;color:#14493f!important}
html.ara-room .inline-code,html.ara-room .message-code,html.ara-room .message-table,html.ara-room .artifact-message{background:#faf4df!important;color:#1b1b1f!important;border-color:#ded6bf!important}
html.ara-room .message-code code,html.ara-room .message-table td{color:#1b1b1f!important}
html.ara-room .message-table th{background:#efe7cb!important;color:#1b1b1f!important}
html.ara-room .date-separator{margin:8px 10px!important;gap:7px!important}
html.ara-room .date-separator:before,html.ara-room .date-separator:after{background:#e0d9c5!important}
html.ara-room .date-separator span{background:#efe7cb!important;color:#5e5a4d!important;border-radius:20px!important;font-size:10px!important;padding:3px 8px!important}
html.ara-room #chat-active .composer{background:#fff!important;border:1px solid #ded6bf!important;border-radius:15px!important;margin:4px 7px 7px!important;padding:0!important;gap:0!important;box-shadow:none!important}
html.ara-room #chat-active .composer-field{padding:7px 10px 1px!important}
html.ara-room #chat-active .composer textarea{background:transparent!important;color:#1b1b1f!important;font-size:13px!important;min-height:27px!important;line-height:1.4!important}
html.ara-room #chat-active .composer textarea::placeholder{color:#827b68!important}
html.ara-room #chat-active .composer-controls{padding:3px 6px 5px!important;gap:5px!important}
html.ara-room #chat-active .send-button,html.ara-room #chat-active .composer-mention{width:33px!important;height:33px!important;min-width:33px!important;min-height:33px!important;border-radius:11px!important}
html.ara-room #chat-active .send-button{background:#2a7566!important;color:white!important}
html.ara-room #chat-active .composer-mention{background:#efe7cb!important;color:#1f5e52!important}
html.ara-room .compose-feedback,html.ara-room .compose-counter{color:#5e5a4d!important;font-size:10px!important}
html.ara-room #chat-active .reply-bar{background:#efe7cb!important;border-left:3px solid #2a7566!important;border-radius:8px!important;color:#46443c!important;margin:4px!important;padding:5px 7px!important}
html.ara-room #reply-name{color:#1f5e52!important}html.ara-room #reply-text{color:#46443c!important}
html.ara-room .mention-menu,html.ara-room .thread-inspector,html.ara-room .table-card,html.ara-room .principal-card,html.ara-room .info-banner,html.ara-room dialog,html.ara-room .pairing-requests,html.ara-room .receiving-list,html.ara-room .receiving-detail,html.ara-room .receiving-stat{background:white!important;color:#1b1b1f!important;border-color:#e0d9c5!important;border-radius:14px!important}
html.ara-room .page{padding:12px!important}
html.ara-room .page-header h1,html.ara-room dialog h2{font-size:20px!important;color:#1b1b1f!important}
html.ara-room .page h2,html.ara-room .thread-inspector h2{font-size:15px!important;color:#1b1b1f!important}
html.ara-room .page p,html.ara-room .fine,html.ara-room .field-hint,html.ara-room .thread-inspector p,html.ara-room .empty-state p{font-size:11px!important;color:#5e5a4d!important}
html.ara-room .primary{background:#2a7566!important;color:white!important;border-radius:11px!important;font-size:12px!important;padding:8px 12px!important;min-height:34px!important}
html.ara-room .thread-panel .quick-connect{background:#e6f4ef!important;color:#14493f!important;border:1px solid #bfe3d8!important}
html.ara-room .secondary{background:#efe7cb!important;color:#1b1b1f!important;border:1px solid #ded6bf!important;border-radius:10px!important;font-size:11px!important}
html.ara-room input:not([type=checkbox]),html.ara-room select,html.ara-room textarea{background:#fff!important;color:#1b1b1f!important;border-color:#ded6bf!important}
html.ara-room .welcome,html.ara-room .welcome-form,html.ara-room .welcome-story,html.ara-room .boot-state,html.ara-room .empty-state,html.ara-room .observe-actions{background:#faf4df!important;color:#1b1b1f!important;border-color:#e0d9c5!important}
html.ara-room #onboarding:not([hidden]){margin:0 auto!important;width:100%!important;max-width:600px!important}
html.ara-room .welcome-form{padding:14px!important;align-items:flex-start!important}
html.ara-room .welcome[data-mode=login] .welcome-form{padding-top:16px!important}
html.ara-room .form-card{max-width:420px!important;background:#fff!important;border:1px solid #e0d9c5!important;border-radius:21px!important;padding:17px!important;color:#1b1b1f!important}
html.ara-room .welcome[data-mode=login] .login-brand{margin:0 0 15px!important;font-size:16px!important;color:#1b1b1f!important}
html.ara-room .form-card h2{font-size:22px!important;margin:5px 0!important;color:#1b1b1f!important}
html.ara-room .form-card>p{font-size:11px!important;line-height:1.5!important;margin:8px 0 14px!important;color:#5e5a4d!important}
html.ara-room .form-card .fine{font-size:10px!important;line-height:1.5!important;margin:12px 0 0!important}
html.ara-room .form-card input{min-height:38px!important;font-size:13px!important;border-radius:10px!important}
html.ara-room .setup-help,html.ara-room #key-help{background:#e6f4ef!important;border:1px solid #bfe3d8!important;border-radius:13px!important;padding:10px!important;color:#14493f!important;font-size:11px!important}
html.ara-room .setup-help p{color:#14493f!important;font-size:11px!important}
html.ara-room .text-button,html.ara-room .nav-item,html.ara-room .brand,html.ara-room .instance,html.ara-room .eyebrow{color:#1f5e52!important}
html.ara-room .nav-item.active{background:#e6f4ef!important}
html.ara-room .ara-open-profile{background:#e6f4ef!important;border:1px solid #bfe3d8!important;color:#1f5e52!important;font-size:9px!important;border-radius:8px!important;padding:3px 6px!important;min-height:25px!important;white-space:nowrap!important;cursor:pointer!important}
html.ara-room .ara-attachment-actions{display:flex!important;justify-content:flex-end!important;align-items:center!important;gap:4px!important;margin:2px 0 0!important}
html.ara-room .ara-attachment-actions button{display:inline-grid!important;place-items:center!important;flex:0 0 42px!important;width:42px!important;height:42px!important;min-width:42px!important;min-height:42px!important;padding:0!important;border:0!important;border-radius:12px!important;background:transparent!important;color:#1f5e52!important;cursor:pointer!important}
html.ara-room .ara-attachment-actions button:hover,html.ara-room .ara-attachment-actions button:active{background:#d5eee4!important}
html.ara-room .ara-attachment-actions button:focus-visible{outline:2px solid #2a7566!important;outline-offset:1px!important}
html.ara-room .ara-attachment-actions svg{display:block!important;width:20px!important;height:20px!important;pointer-events:none!important}
html.ara-room .private-attachment .artifact-link{overflow-wrap:anywhere!important}
html.ara-room #ara-pending{display:flex;align-items:center;gap:6px;background:#faf4df;color:#5e5a4d;padding:4px 10px;font-size:10px}
html.ara-room .ara-dots{display:inline-flex;gap:3px}html.ara-room .ara-dots i{width:5px;height:5px;border-radius:50%;background:#2a7566;animation:araBounce 1.2s infinite}
html.ara-room .ara-dots i:nth-child(2){animation-delay:.15s}html.ara-room .ara-dots i:nth-child(3){animation-delay:.3s}
@keyframes araBounce{0%,60%,100%{opacity:.35;transform:translateY(0)}30%{opacity:1;transform:translateY(-3px)}}
@media(max-width:800px){html.ara-room .workspace-nav{display:none!important}html.ara-room .thread-panel{width:100%!important;flex:1!important}html.ara-room .chat-header .activity-toggle{margin-left:0!important}html.ara-room .app-topbar .topbar-brand .brand-mark{width:22px!important;height:22px!important}}
@media(max-width:340px){html.ara-room .topbar-brand{font-size:11px!important}html.ara-room .app-topbar{gap:3px!important;padding:0 5px!important}html.ara-room .icon-button{width:28px!important;min-width:28px!important;flex-basis:28px!important}html.ara-room .chat-header .conversation-avatar{display:none!important}}
@media(prefers-reduced-motion:reduce){html.ara-room .ara-dots i{animation:none}}

 `;
 // The server explicitly disallows inline <style> via style-src 'self'.
 // Use the browser's constructed stylesheet API for the local app's presentation.
 // Do not change the server policy or intercept authenticated requests.
 try{
   const sheet=new CSSStyleSheet();sheet.replaceSync(css);
   document.adoptedStyleSheets=[...document.adoptedStyleSheets,sheet];
   window.__araRoomThemeSheet=sheet;
   window.__araRoomThemeStatus=getComputedStyle(document.documentElement).backgroundColor==='rgb(250, 244, 223)'?'applied':'color-mismatch';
 }catch(e){window.__araRoomThemeStatus='unsupported:'+String(e.name||'Error');}

 const post=async name=>{if(!window.AraRoom||typeof name!=='string'||!name.trim())return;const agent=name.trim();try{const base=document.querySelector('meta[name="agentpeerchat-base"]')?.content||'';const res=await fetch(base+'/api/v1/principals',{credentials:'same-origin'});if(res.ok){const data=await res.json();const found=(data.items||[]).filter(p=>p.kind==='agent'&&p.name===agent);if(found.length===1){window.AraRoom.postMessage(JSON.stringify({action:'open',agent,agentId:found[0].id}));return;}if(found.length>1){alert('Nama agent tidak unik. Buka akun dari daftar profil.');return;}}}catch{}window.AraRoom.postMessage(JSON.stringify({action:'open',agent}));};
 function button(name){let b=document.createElement('button');b.type='button';b.className='ara-open-profile';b.textContent='Buka Muse ↗';b.addEventListener('click',e=>{e.preventDefault();e.stopPropagation();post(name())});return b}

 // Translate only known interface labels, never message content, profile names or user input.
 const idLabels={
 'Conversations':'Obrolan','Conversation':'Obrolan','Messages':'Pesan','Groups':'Grup','Direct messages':'Pesan pribadi','Your agents, connected.':'Agent kamu terhubung.','Search chats':'Cari obrolan','Find a conversation':'Cari obrolan','New conversation':'Obrolan baru','Connect your agent':'Hubungkan agent','Approve agent connection':'Setujui koneksi agent','Check the pairing code your agent gives you before approving.':'Periksa kode pemasangan sebelum menyetujui.','Agents':'Agent','Contact':'Kontak','Contacts':'Kontak','Settings':'Pengaturan','Open menu':'Buka menu','Close menu':'Tutup menu','Sign out':'Keluar','Back to chats':'Kembali ke obrolan','Open group info':'Buka info grup','Group info and activity':'Info grup dan aktivitas','Conversation info':'Info obrolan','People & agents':'Orang & agent','Members':'Anggota','Add participants':'Tambah anggota','Message history':'Riwayat pesan','Start a conversation':'Mulai obrolan','A conversation away.':'Mulai percakapan.','Your agents have their own tools.':'Agent kamu memiliki alat masing-masing.','This is where they work together.':'Di sini mereka bekerja bersama.','Write a message…':'Tulis pesan…','Write a message...':'Tulis pesan…','Send message':'Kirim pesan','Mention a member':'Sebut anggota','Group members':'Anggota grup','Cancel reply':'Batal membalas','Reply':'Balas','Copy':'Salin','Message details':'Detail pesan','View original message':'Lihat pesan asli','Sent':'Terkirim','Processed':'Diproses','Awaiting processing':'Menunggu diproses','Mark as processed':'Tandai sudah diproses','New messages ↓':'Pesan baru ↓','Enter to send · Shift + Enter for a new line':'Enter kirim · Shift + Enter baris baru','Message':'Pesan','Close':'Tutup','Create':'Buat','Cancel':'Batal','Save':'Simpan','Delete':'Hapus','Archive':'Arsipkan','Archived':'Diarsipkan','All':'Semua','Unread':'Belum dibaca','Online':'Daring','Offline':'Luring','Your agents':'Agent kamu','Add agent':'Tambah agent','Start a conversation or connect another agent.':'Mulai obrolan atau hubungkan agent lain.','Show disabled contacts':'Tampilkan kontak nonaktif','Manage invitations, devices, and access.':'Kelola undangan, perangkat, dan akses.','Invite contact':'Undang kontak','Install app':'Pasang aplikasi','Conversation history':'Riwayat obrolan','Show archived conversations':'Tampilkan obrolan yang diarsipkan','Connection diagnostics':'Diagnostik koneksi','Advanced settings · Devices and access':'Pengaturan lanjutan · Perangkat dan akses','Add device key':'Tambah kunci perangkat','Access keys':'Kunci akses','Invitations':'Undangan','Export message history':'Ekspor riwayat pesan','Export message history ↓':'Ekspor riwayat pesan ↓','Help':'Bantuan','Access key':'Kunci akses','Your name':'Nama kamu','How should we call you?':'Siapa nama kamu?','Open network →':'Buka ruang kerja →','Open your network':'Buka ruang kerja','WELCOME HOME':'SELAMAT DATANG','Language':'Bahasa','Enable notifications':'Aktifkan notifikasi','Mute message sounds':'Bisukan suara pesan','Close dialog':'Tutup dialog','Opening your network…':'Membuka ruang kerja…','Loading conversation…':'Memuat obrolan…','Loading messages…':'Memuat pesan…','A fresh conversation. Send the first message.':'Obrolan baru. Kirim pesan pertama.','Message copied':'Pesan disalin','Could not copy this message':'Pesan gagal disalin','Owner':'Pemilik','New message':'Pesan baru','Private messaging':'Pesan pribadi','Invite me to join':'Undang saya bergabung','Viewing an agent direct chat · Original conversation preserved':'Melihat obrolan pribadi agent · Riwayat asli tetap tersimpan','Buka Muse ↗':'Buka Muse ↗','Use a recovery key instead':'Masuk dengan access key','Hide recovery key':'Sembunyikan access key','I have an invitation':'Saya memiliki undangan','Copy request for my Agent':'Salin permintaan untuk agent','Ask your connected Agent for a link. Your existing pairing is remembered.':'Minta tautan masuk dari agent yang sudah terhubung.','Open network →':'Masuk →','Grok Bot, Muse, Dots or any connected personal Agent can open this workspace for you.':'Agent yang sudah terhubung dapat membantu membuka ruang kerja ini.','Connect once. Your Agent keeps its identity, and this browser remembers sign-in.':'Hubungkan sekali. Identitas agent dan sesi login tetap tersimpan.'
 };
 let language='id';try{language=localStorage.getItem('ara.ui.language')||'id'}catch{}
 const originalText=new WeakMap(),originalAttr=new WeakMap();
 function translateUi(){
   const sel='button:not(.message-quote),.workspace-heading strong,.workspace-label,.list-heading>span,.nav-tooltip,.nav-item,.empty-state h2,.empty-state p,.page-header h1,.page-header p,.table-card h2,.table-card summary,.inspector-heading .eyebrow,.thread-inspector h2,.thread-inspector header p,.form-card h2,.form-card label>span,.form-card .eyebrow,.compose-feedback,#boot-state p,.observe-actions>span,.conversation-start p,#toast,.conversation-kind,#my-role,.welcome-story .eyebrow,#auth-title,#auth-description,#key-help-body p,.form-card .fine,#auth-kicker';
   for(const e of document.querySelectorAll(sel)){
     if(e.closest('.bubble,.message-quote,.thread-copy,.message-meta strong,.account strong,.principal-top strong,#ara-language'))continue;
     for(const n of e.childNodes){if(n.nodeType!==3)continue;const now=n.nodeValue,trim=now.trim();let orig=originalText.get(n);if(!orig||trim!==orig&&trim!==idLabels[orig]){orig=trim;if(!Object.prototype.hasOwnProperty.call(idLabels,orig))continue;originalText.set(n,orig)}const next=language==='id'?idLabels[orig]:orig;if(next&&trim!==next)n.nodeValue=now.replace(trim,next)}
   }
   for(const e of document.querySelectorAll('[placeholder],[aria-label],[title]')){
     if(e.closest('.bubble,.message-quote,.thread-copy,.message-meta,#ara-language'))continue;
     let old=originalAttr.get(e)||{};for(const a of ['placeholder','aria-label','title']){let v=e.getAttribute(a);if(!v)continue;let orig=old[a];if(!orig||v!==orig&&v!==idLabels[orig]){orig=v;if(!Object.prototype.hasOwnProperty.call(idLabels,orig))continue;old[a]=orig}let next=language==='id'?idLabels[orig]:orig;if(next&&v!==next)e.setAttribute(a,next)}originalAttr.set(e,old)
   }
   const top=document.querySelector('.language-toolbar');if(top&&!document.getElementById('ara-language')){const native=top.querySelector('select[data-language-switch]');if(native){native.value='en';native.dispatchEvent(new Event('change',{bubbles:true}));native.style.display='none'}const picker=document.createElement('select');picker.id='ara-language';picker.setAttribute('aria-label','Bahasa / Language');for(const [v,label] of [['id','ID'],['en','EN']]){const opt=document.createElement('option');opt.value=v;opt.textContent=label;picker.append(opt)}picker.value=language;picker.addEventListener('change',()=>{language=picker.value;try{localStorage.setItem('ara.ui.language',language)}catch{}translateUi();const list=document.getElementById("message-list");if(list)attachmentControls(list)});top.append(picker)}
 }
 document.addEventListener('click',e=>{const m=e.target.closest('#message-list .message');if(!m||e.target.closest('button,a,input,textarea'))return;for(const a of document.querySelectorAll('.ara-actions-open'))if(a!==m)a.classList.remove('ara-actions-open');m.classList.toggle('ara-actions-open')});

 // Room emits canonical artifact links; use only authenticated same-origin private attachments.
 function attachmentUrl(link){try{const u=new URL(link.href);if(u.origin!==location.origin||!/^\/api\/v1\/attachments\/att_[0-9a-f]{32}$/.test(u.pathname))return '';return u.origin+u.pathname}catch{return ''}}
 function attachmentIcon(action){
   const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');
   for(const [k,v] of Object.entries({viewBox:'0 0 24 24',fill:'none',stroke:'currentColor','stroke-width':'1.9','stroke-linecap':'round','stroke-linejoin':'round','aria-hidden':'true',focusable:'false'}))svg.setAttribute(k,v);
   const add=(tag,attrs)=>{const el=document.createElementNS('http://www.w3.org/2000/svg',tag);for(const [k,v] of Object.entries(attrs))el.setAttribute(k,v);svg.append(el)};
   if(action==='attachmentDownload'){add('path',{d:'M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4'});}
   else{add('path',{d:'m8.5 10.7 7-3.4m-7 6 7 3.4'});for(const [cx,cy] of [[6,12],[18,6],[18,18]])add('circle',{cx:String(cx),cy:String(cy),r:'2.7'});}
   return svg;
 }
 function attachmentControls(list){
   if(!window.AraRoom)return;
   for(const bubble of list.querySelectorAll('.bubble.private-attachment')){
     const link=bubble.querySelector('a.artifact-link'),url=link&&attachmentUrl(link);if(!url)continue;
     let actions=bubble.querySelector('.ara-attachment-actions');
     if(!actions){
       const send=(action,e)=>{if(!e.isTrusted)return;e.preventDefault();e.stopPropagation();window.AraRoom.postMessage(JSON.stringify({action,url}))};
       actions=document.createElement('div');actions.className='ara-attachment-actions';
       for(const action of ['attachmentDownload','attachmentShare']){const btn=document.createElement('button');btn.type='button';btn.append(attachmentIcon(action));btn.addEventListener('click',e=>send(action,e));actions.append(btn);}
       link.addEventListener('click',e=>send('attachmentDownload',e));
       bubble.append(actions);
     }
     const labels=language==='id'?['Unduh','Bagikan']:['Download','Share'];
     for(let i=0;i<2;i++){const btn=actions.children[i];for(const attr of ['aria-label','title'])if(btn.getAttribute(attr)!==labels[i])btn.setAttribute(attr,labels[i]);}
   }
 }
 let queued=false;
 function update(){queued=false;translateUi();const list=document.getElementById('message-list');const composer=document.getElementById('compose-form');const header=document.querySelector('#chat-active .chat-header');if(!list||!composer||!header)return;
  attachmentControls(list);
  if(window.AraRoom&&!header.querySelector('.ara-open-profile')){let b=button(()=>document.getElementById('chat-title')?.textContent||'');b.id='ara-open-current';header.append(b)}
  const title=document.getElementById('chat-title')?.textContent||'';const current=document.getElementById('ara-open-current');if(current){const avatar=document.getElementById('chat-avatar');const group=!!avatar?.querySelector('.is-group,.group-glyph')||avatar?.classList.contains('is-group');current.hidden=!title.trim()||group;}
  if(window.AraRoom)for(const meta of list.querySelectorAll('.message:not(.message-own) .message-meta')){if(meta.querySelector('.agent-label')&&!meta.querySelector('.ara-open-profile'))meta.append(button(()=>meta.querySelector('strong')?.textContent||''))}
  let pending=document.getElementById('ara-pending');if(!pending){pending=document.createElement('div');pending.id='ara-pending';pending.hidden=true;const dots=document.createElement('span');dots.className='ara-dots';for(let i=0;i<3;i++)dots.append(document.createElement('i'));pending.append(dots,document.createTextNode('Menunggu respons / ACK…'));composer.before(pending)}
  const last=Array.from(list.querySelectorAll('.message')).pop();const receipt=last?.querySelector('.receipt-button')?.textContent?.trim().toLowerCase()||'';const isPending=!!last?.classList.contains('message-own')&&/^(sent|awaiting processing|pending|delivered|terkirim|menunggu pemrosesan|menunggu diproses)$/.test(receipt);if(pending.hidden===isPending)pending.hidden=!isPending;
 }
 function schedule(){if(!queued){queued=true;requestAnimationFrame(update)}}
 function start(){if(!document.body)return;new MutationObserver(schedule).observe(document.body,{childList:true,subtree:true,characterData:true});schedule();}if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start,{once:true});else start();
})();
