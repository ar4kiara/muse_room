(function readDesk(key){
 if(location.origin!=='https://muse.ai'||!/^\/(?:chat(?:\/[\w-]+)?|c\/[\w-]+|app|home)?\/?$/.test(location.pathname))return 'changed';
 const tag='AMS-'+key;
 const valid=n=>!n.closest('[hidden],[aria-hidden=true],[data-status=failed],[data-status=error],[data-status=pending]');
 const role=r=>'[data-message-role="'+r+'"],[data-author-role="'+r+'"],[aria-label*="'+r+' message" i],[data-testid*="'+r+'-message" i]';
 const seen=Array.from(document.querySelectorAll(role('user'))).some(n=>valid(n)&&n.innerText?.trim().startsWith(tag));
 const reports=[];
 for(const n of document.querySelectorAll(role('assistant'))){
  if(!valid(n)||n.closest('[aria-busy=true],[data-status=streaming]'))continue;
  const s=(n.innerText||'').trim();
  if(!s.startsWith(tag)||!new RegExp('^'+tag+' +(PROSES|HASIL|KENDALA)\\s','i').test(s))continue;
  const links=Array.from(n.querySelectorAll('a[href]')).filter(a=>a.href.startsWith('https://muse.ai/')&&a.href.length<2048).slice(0,5).map(a=>({name:(a.innerText||'Buka').slice(0,90),url:a.href}));
  reports.push({text:s.slice(0,40000),links});
 }
 const permission=!!document.querySelector?.('[data-testid*="approval-request"],[data-testid*="pending-approval"],[data-testid*="approval-card"]');
 return {seen,permission,reports:reports.slice(-5)};
})