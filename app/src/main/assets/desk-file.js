(function(op,payload,key){
 if(location.origin!=='https://muse.ai'||!/^\/(?:chat(?:\/[\w-]+)?|c\/[\w-]+|app|home)?\/?$/.test(location.pathname)||document.querySelector('[data-testid*="group-chat"],[data-testid*="shared-chat"]'))return 'changed';
 const fields=[...document.querySelectorAll('textarea,[contenteditable=true],[contenteditable=""],[contenteditable=plaintext-only]')].filter(e=>e.getClientRects().length&&(e.value||e.innerText||'').trim().startsWith('AMS-'+key));
 if(fields.length!==1)return 'draft';
 const root=fields[0].closest('form,[data-testid*="composer" i]')||fields[0].parentElement?.parentElement;
 if(!root||root===document.body)return 'draft';
 const inputs=[...root.querySelectorAll('input[type=file]')];
 if(op==='attach'){
  if(document.__amsFile||inputs.length!==1||inputs[0].files.length||root.querySelector('[data-testid*="attachment-preview"],[data-testid*="file-preview"]'))return 'ambiguous';
  const dt=new DataTransfer(),raw=atob(payload.bytes),buf=new Uint8Array(raw.length);
  for(let i=0;i<buf.length;i++)buf[i]=raw.charCodeAt(i);
  dt.items.add(new File([buf],payload.name,{type:payload.type}));
  document.__amsFile={key,name:payload.name,root};
  inputs[0].files=dt.files;
  inputs[0].dispatchEvent(new Event('change',{bubbles:true}));
  return 'attached';
 }
 const proof=document.__amsFile;
 if(proof?.key!==key||root!==proof.root||root.querySelector('[aria-busy=true],[role=progressbar],[data-status=error],[data-status=failed]'))return 'waiting';
 const previews=root.querySelectorAll('[data-testid*="attachment-preview"],[data-testid*="file-preview"],[data-pel-click="chat_remove_attachment_click"]');
 if(!previews.length||root.querySelectorAll('[data-pel-click="chat_remove_attachment_click"]').length>1)return 'waiting';
 if(inputs.some(e=>e.files.length&&(e.files.length!==1||e.files[0].name!==proof.name)))return 'changed';
 return 'ready';
})