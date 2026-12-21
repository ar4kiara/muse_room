// Runs on the selected Muse profile only. Bulk mode uses the root page in an isolated session.
(function invitation(mode,text,expected,background=false){
 if(location.origin!=='https://muse.ai'||location.href!==expected||(!background&&document.hidden))return 'changed';
 if(background&&/^\/(?:auth|login|sign-in|signin)(?:\/|$)/i.test(location.pathname))return 'login';
 if(background&&(!/^\/(?:chat(?:\/[a-zA-Z0-9_-]+)?|c\/[a-zA-Z0-9_-]+|app|home)?\/?$/.test(location.pathname)||/share|group|invite|public|recipient/i.test(location.search+location.hash)||document.querySelector('[data-testid*="group-chat"],[data-testid*="shared-chat"],[data-pel-click="chat_remove_attachment_click"]')))return 'changed';
 const visible=e=>e&&e.getClientRects().length>0&&(typeof getComputedStyle!=='function'||(getComputedStyle(e).visibility==='visible'&&Number(getComputedStyle(e).opacity)>0))&&!e.closest('[hidden],[aria-hidden=true],[inert]');
 const outgoing=()=>[...document.querySelectorAll('[data-message-role="user"],[data-author-role="user"],[aria-label*="User message" i],[data-testid*="user-message" i]')].filter(visible);
 const key=e=>e.getAttribute('data-message-id')||e.id;
 const norm=v=>String(v||'').replace(/\s+/g,' ').trim();
 if(mode==='verify'){
  const before=document.__amsBefore;
  if(!before)return 'unknown';
  return outgoing().some(e=>key(e)&&!before.has(key(e))&&!e.closest('[aria-busy=true],[data-status="failed"],[data-status="pending"],[data-status="error"]')&&norm(e.innerText)===norm(text))?'seen':'unknown';
 }
 if(background&&document.readyState==='loading')return 'loading';
 if(background&&document.querySelector('input[type="password"],[data-testid="login-form"]')&&
    [...document.querySelectorAll('input[type="password"],[data-testid="login-form"]')].some(visible))return 'login';
 let fields=[...document.querySelectorAll('textarea,[contenteditable="true"],[contenteditable=""],[contenteditable="plaintext-only"],input[type="text"][role="textbox"]')].filter(e=>visible(e)&&!e.disabled&&!e.readOnly&&!e.closest('[role=dialog],header,nav,[role=search]')&&!/search|cari/i.test(e.placeholder||e.getAttribute('aria-label')||''));
 if(fields.length>1){
  const marked=fields.filter(e=>e.hasAttribute?.('data-hatch-composer-prehydration-input')||e.closest('[data-testid*="composer" i]'));
  if(marked.length===1)fields=marked;
 }
 if(fields.length!==1)return 'ambiguous';
 const input=fields[0],read=()=>String(input.value??input.innerText??'').trim();
 const muse=input.hasAttribute?.('data-hatch-composer-prehydration-input')||/^(message|pesan|ask muse|kirim pesan)( muse)?[.… ]*$/i.test(input.placeholder||'');
 if(background&&!muse&&!input.closest('[data-testid*="composer" i]')&&!document.querySelector('[data-pel-click="chat_send_message"]'))return 'ambiguous';
 const form=input.form||input.closest('form');
 const root=form||input.closest('form,[data-testid*="composer" i]')||input.parentElement?.parentElement;
 if(!root||root===document.body||root.querySelector('input[type=file]:valid:not(:placeholder-shown)[required], [data-testid*="attachment-preview"], [data-testid*="file-preview"]')||[...root.querySelectorAll('input[type=file]')].some(e=>e.files?.length))return 'ambiguous';
 if(mode==='send'){
  if(!text||read()!==text)return 'draft';
  const candidates='button,[role=button],input[type=submit]';
  const label=b=>[b.getAttribute('aria-label'),b.getAttribute('title'),b.innerText,b.tagName==='INPUT'?b.value:'',b.querySelector?.('svg title')?.textContent].filter(Boolean).join(' ').trim();
  const safe=b=>visible(b)&&!b.closest('[role=dialog],nav,header,[role=menu]')&&
   !/stop|cancel|batal|henti|mic|voice|rekam|audio|camera|attach|lampir|share|bagikan|upload|unggah|delete|hapus|invite|regenerate|feedback|edit/i.test(label(b)+' '+(b.getAttribute('data-testid')||''))&&
   (!b.form||b.form===form)&&!b.hasAttribute?.('formaction');
  const scoped=b=>!root.contains||root.contains(b)||(form&&b.form===form);
  const marked=[...new Set(background?[...document.querySelectorAll('[data-pel-click="chat_send_message"]')].map(e=>e.closest(candidates)||e).filter(safe):[])];
  const local=marked.filter(scoped);
  const controls=[...root.querySelectorAll(candidates)].filter(safe);
  const named=b=>[b.getAttribute('aria-label'),b.getAttribute('title'),b.innerText,b.querySelector?.('svg title')?.textContent,b.tagName==='INPUT'?b.value:''].some(v=>/^(send|kirim)( (message|pesan|prompt|chat))?( (to|ke) muse)?(\s*\((ctrl\+|cmd\+)?enter\))?$/i.test((v||'').trim()))||
    /^(?:(?:hatch|chat|composer|prompt|message)[_-])*send(?:[_-](?:message|prompt|chat))?(?:[_-](?:button|btn))?$/i.test(b.getAttribute('data-testid')||'');
  let senders=local.length?local:controls.filter(named);
  // A dedicated Muse marker can live beside the editor in a sibling toolbar.
  if(!senders.length&&marked.length===1&&fields.length===1&&root.parentElement&&root.parentElement!==document.body&&
     root.parentElement.contains(marked[0])&&root.parentElement.querySelectorAll('textarea,[contenteditable=true],input[role=textbox]').length===1)senders=marked;
  if(!senders.length&&form&&muse){
   const submits=controls.filter(b=>b.getAttribute('type')==='submit'&&b.form===form);
   if(submits.length===1&&!label(submits[0])&&!submits[0].getAttribute('data-testid')&&
      form.querySelectorAll('textarea,[contenteditable=true],input:not([type=hidden]):not([type=file]):not([type=submit])').length===1&&
      !form.hasAttribute('action')&&!form.hasAttribute('target'))senders=submits;
  }
  if(!senders.length)return 'missing';
  if(senders.length!==1)return 'draft';
  if(senders[0].matches?.(':disabled')||senders[0].disabled||senders[0].getAttribute('aria-disabled')==='true')return 'disabled';
  if(background){
   if(document.__amsBefore)return 'duplicate';
   document.__amsBefore=new Set(outgoing().map(key).filter(Boolean));
  }
  senders[0].click();return 'clicked';
 }
 if(read())return 'occupied';
 if(mode==='check')return 'ready';
 if(mode!=='fill'||!text)return 'changed';
 input.focus();
 if(['TEXTAREA','INPUT'].includes(input.tagName)){
  Object.getOwnPropertyDescriptor(input.tagName==='INPUT'?HTMLInputElement.prototype:HTMLTextAreaElement.prototype,'value').set.call(input,text);
  input.dispatchEvent(new Event('input',{bubbles:true}));
  input.dispatchEvent(new Event('change',{bubbles:true}));
 }else if(!document.execCommand('insertText',false,text)){
  if(read())return 'manual';
  input.textContent=text;
  input.dispatchEvent(new Event('input',{bubbles:true}));
 }
 return read()===text?'filled':'manual';
})
