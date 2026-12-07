(() => {
  'use strict';
  if(location.origin!=='https://muse.ai'||window.__araObserverInstalled)return;
  window.__araObserverInstalled=true;
  const bridge=window.AraMuse;if(!bridge)return;
  const emit=(data)=>{try{bridge.postMessage(JSON.stringify(data))}catch{}};
  const txt=e=>(e?.innerText||'').trim();
  let last='',timer=0,baseline=null,settled=false,session={};
  const clean=s=>String(s||'').trim().slice(0,160);
  const pct=s=>{const m=s.match(/(\d{1,3})\s*%\s*(?:used|terpakai)/i);return m?Math.min(100,Math.max(0,Number(m[1]))):null};
  function visible(e){return e&&e.getClientRects().length>0}
  function quota(){
    const panels=[...document.querySelectorAll('[role="dialog"],[data-testid*="settings"],[data-testid*="usage"],main')].filter(visible);
    for(const panel of panels){
      const lines=txt(panel).split(/\n/).map(x=>x.trim()).filter(Boolean);
      const i=lines.findIndex(x=>/^(usage|penggunaan)$/i.test(x));if(i<0)continue;
      const block=lines.slice(i+1,i+26);const split=block.findIndex(x=>/additional\s+tokens|token tambahan/i.test(x));
      const weekly=(split<0?block:block.slice(0,split)).join('\n'),extra=split<0?'':block.slice(split).join('\n');
      const w=pct(weekly),a=pct(extra);if(w===null&&a===null)continue;
      const reset=weekly.match(/(?:weekly limit resets?(?: on)?|reset mingguan)\s*([^\n]+)/i);
      return {weekly:w,additional:a,reset:clean(reset?.[1]),additionalText:clean(extra.match(/(?:\([^)]*left[^)]*\)|never expires|tidak kedaluwarsa)/i)?.[0]),at:Date.now()};
    }return null;
  }
  function scan(force=false){
    const result={type:'snapshot',...session};
    const identity=document.querySelector('header [data-testid*="user"],[data-testid="hatch-status-panel-sliding-surface"] [data-testid*="identity"]');
    if(visible(identity)&&txt(identity))result.name=clean(txt(identity).split('\n')[0]);
    const panel=document.querySelector('[data-testid="hatch-status-panel-sliding-surface"]');
    if(visible(panel)){
      const text=txt(panel),ap=text.match(/(?:approvals?|persetujuan)\s*\(?\s*(\d+)\s*\)?/i);
      if(ap)result.approvals=Number(ap[1]);else if(/no (?:pending )?approvals|tidak ada persetujuan/i.test(text))result.approvals=0;
      const heading=[...panel.querySelectorAll('h2,h3,h4,[role="heading"]')].find(e=>/scheduled tasks?|tugas terjadwal/i.test(txt(e)));
      if(heading){const section=heading.nextElementSibling;if(section)result.tasks=[...section.querySelectorAll('li,[role="listitem"],p')].map(e=>clean(txt(e))).filter(Boolean).slice(0,30);}
    }
    const q=quota();if(q){delete q.at;result.quota=q;}
    const key=JSON.stringify(result);if(Object.keys(result).length>1&&(force||key!==last)){last=key;emit(result);}
    const msgs=[...document.querySelectorAll('[aria-label*="Assistant message" i],[data-testid*="assistant-message" i]')];
    const ids=msgs.map(e=>e.getAttribute('data-message-id')||e.getAttribute('id')||txt(e).slice(0,90)).filter(Boolean);
    if(settled&&baseline&&ids.length>baseline.length&&baseline.every((v,i)=>ids[i]===v))emit({type:'message'});
    baseline=ids;
  }
  // Observe responses to the site's own existing same-origin session calls only.
  // No private action IDs, access tokens, replay requests or login bypass.
  const original=window.fetch;
  if(typeof original==='function')window.fetch=async function(...args){
    const res=await original.apply(this,args);
    try{const url=new URL(typeof args[0]==='string'?args[0]:args[0]?.url||String(args[0]),location.href);
      if(url.origin===location.origin&&url.pathname==='/api/session'){
        if(res.status===401){session={expired:true};scan();}
        else if(res.ok){res.clone().json().then(v=>{session={expired:false};if(typeof v.vm_state==='string')session.vmState=clean(v.vm_state);else if(typeof v.status==='string')session.vmState=clean(v.status);if(typeof v.vm_name==='string')session.vmName=clean(v.vm_name);scan();}).catch(()=>{});}
      }
    }catch{}return res;
  };
  const shortcuts={chat:'hatch-chat-switcher-trigger',search:'hatch-nav-search',settings:'hatch-dock-more',quota:'hatch-dock-more'};
  window.araMuseAction=function(action){
    if(action==='approval'){
      const candidates=[...document.querySelectorAll('button,[role="button"]')].filter(visible);
      const b=candidates.find(e=>/^(approvals?|persetujuan)(\s*\(?\d+\)?)?$/i.test(txt(e))||/approval/i.test(e.getAttribute('aria-label')||''));
      if(b){b.click();return true;}scan(true);return false;
    }
    if(action==='quota'&&quota()){scan(true);return true;}
    const e=document.querySelector('[data-testid="'+(shortcuts[action]||'none')+'"]');
    if(e&&visible(e)){e.click();setTimeout(()=>scan(true),800);return true;}
    if(action==='quota'){scan(true);return !!quota();}return false;
  };
  function schedule(){clearTimeout(timer);timer=setTimeout(scan,700)}
  new MutationObserver(schedule).observe(document.documentElement,{childList:true,subtree:true,characterData:true});
  setTimeout(()=>{scan(true);settled=true;},2000);
})();
