// Runs on the selected Muse profile only. Bulk mode uses the root page in an isolated session.
(function invitation(mode,text,expected,background=false){
 if(location.origin!=='https://muse.ai'||location.href!==expected||(!background&&document.hidden))return 'changed';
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
 let fields=[...document.querySelectorAll('textarea,[contenteditable="true"],[contenteditable=""],[contenteditable="plaintext-only"],input[type="text"][role="textbox"]')].filter(e=>visible(e)&&!e.disabled&&!e.readOnly&&!e.closest('[role=dialog],header,nav,[role=search]')&&!/search|cari/i.test(e.placeholder||e.getAttribute('aria-label')||''));
 if(fields.length>1){
  const marked=fields.filter(e=>e.hasAttribute?.('data-hatch-composer-prehydration-input')||e.closest('[data-testid*="composer" i]'));
  if(marked.length===1)fields=marked;
 }
 if(fields.length!==1)return 'ambiguous';
 const input=fields[0],read=()=>String(input.value??input.innerText??'').trim();
 const muse=input.hasAttribute?.('data-hatch-composer-prehydration-input')||/^(message|pesan|ask muse|kirim pesan)( muse)?[.… ]*$/i.test(input.placeholder||'');
 if(background&&!muse&&!input.closest('[data-testid*="composer" i]')&&!document.querySelector('[data-pel-click="chat_send_message"]'))return 'ambiguous';
 const root=input.closest('form,[data-testid*="composer" i]')||input.parentElement?.parentElement;
 if(!root||root===document.body||root.querySelector('input[type=file]:valid:not(:placeholder-shown)[required], [data-testid*="attachment-preview"], [data-testid*="file-preview"]')||[...root.querySelectorAll('input[type=file]')].some(e=>e.files?.length))return 'ambiguous';
 const exact=background?[...document.querySelectorAll('[data-pel-click="chat_send_message"]')].map(e=>e.closest('button,[role=button]')||e).filter(b=>visible(b)&&(!root.contains||root.contains(b))):[];
 const senders=exact.length?exact:[...root.querySelectorAll('button,[role=button]')].filter(b=>visible(b)&&(/^(send|kirim)( (message|pesan|prompt))?$/i.test((b.getAttribute('aria-label')||b.getAttribute('title')||b.innerText||'').trim())||/^(?:hatch-)?(?:chat-|composer-)?send(?:-message)?-button$/i.test(b.getAttribute('data-testid')||'')));
 if(mode==='send'){
  if(!text||read()!==text)return 'draft';
  if(!senders.length)return 'missing';
  if(senders.length!==1)return 'draft';
  if(senders[0].disabled||senders[0].getAttribute('aria-disabled')==='true')return 'disabled';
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
