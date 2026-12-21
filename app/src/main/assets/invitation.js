// Runs on the selected Muse profile only. Bulk mode uses the root page in an isolated session.
(function invitation(mode,text,expected){
 if(location.origin!=='https://muse.ai'||location.href!==expected||document.hidden)return 'changed';
 const visible=e=>e&&e.getClientRects().length>0&&!e.closest('[hidden],[aria-hidden=true],[inert]');
 const fields=[...document.querySelectorAll('textarea,[contenteditable="true"]')].filter(e=>visible(e)&&!e.disabled&&!e.readOnly&&!e.closest('[role=dialog],header,nav,[role=search]')&&!/search|cari/i.test(e.placeholder||e.getAttribute('aria-label')||''));
 if(fields.length!==1)return 'ambiguous';
 const input=fields[0],read=()=>String(input.value??input.innerText??'').trim();
 const root=input.closest('form,[data-testid*="composer" i]')||input.parentElement?.parentElement;
 if(!root||root===document.body||root.querySelector('input[type=file]:valid:not(:placeholder-shown)[required], [data-testid*="attachment-preview"], [data-testid*="file-preview"]')||[...root.querySelectorAll('input[type=file]')].some(e=>e.files?.length))return 'ambiguous';
 const senders=[...root.querySelectorAll('button,[role=button]')].filter(b=>visible(b)&&(/^(send|kirim)( (message|pesan|prompt))?$/i.test((b.getAttribute('aria-label')||b.getAttribute('title')||b.innerText||'').trim())||/^(?:hatch-)?(?:chat-|composer-)?send(?:-message)?-button$/i.test(b.getAttribute('data-testid')||'')));
 if(mode==='send'){
  if(!text||read()!==text||senders.length!==1||senders[0].disabled||senders[0].getAttribute('aria-disabled')==='true')return 'draft';
  senders[0].click();return 'clicked';
 }
 if(read())return 'occupied';
 if(mode==='check')return 'ready';
 if(mode!=='fill'||!text)return 'changed';
 input.focus();
 if(input.tagName==='TEXTAREA'){
  Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value').set.call(input,text);
  input.dispatchEvent(new Event('input',{bubbles:true}));
 }else if(!document.execCommand('insertText',false,text))return 'manual';
 return read()===text?'filled':'manual';
})
