(() => {
  'use strict';
  if(location.origin!=='https://muse.ai'||window.__araObserverInstalled)return;
  const bridge=window.AraMuse;if(!bridge)return;
  window.__araObserverInstalled=true;
  const emit=(data)=>{try{bridge.postMessage(JSON.stringify(data))}catch{}};
  const txt=e=>(e?.innerText||'').trim();
  let last='',timer=0,baseline=null,settled=false,session={};
  const clean=s=>String(s||'').trim().slice(0,160);
  const clamp=v=>typeof v==='number'&&Number.isFinite(v)?Math.max(0,Math.min(100,Math.round(v))):null;
  const pct=s=>{const m=String(s||'').match(/(\d{1,3})\s*%\s*(?:used|terpakai|digunakan|pemakaian)/i);return m?clamp(Number(m[1])):null};
  function visible(e){return e&&e.getClientRects().length>0}
  function normalizeQuota(sub){
    if(!sub||typeof sub!=='object')return null;
    const u=sub.usage||{};
    const weekly=clamp(u.percentUsed)??pct(sub.usageRowValueLabel);
    let additional=pct(sub.topupRowValueLabel);
    if(additional===null&&typeof sub.topupTotal==='number'&&sub.topupTotal>0&&typeof sub.topupBalance==='number')additional=clamp(100*(1-sub.topupBalance/sub.topupTotal));
    const additionalText=clean(sub.topupRowValueLabel);
    if(weekly===null&&additional===null&&!additionalText)return null;
    let reset=clean(sub.statusSubtitle);
    if(!reset&&Number(u.resetsAt)>0){const d=new Date(Number(u.resetsAt)*1000);if(Number.isFinite(d.getTime()))reset=d.toLocaleDateString('id-ID',{day:'numeric',month:'short'});}
    return {weekly,additional,reset,additionalText,plan:clean(sub.usageRowLabel||sub.tier?.name),permanent:!!(Number(sub.topupTotal)>0||Number(sub.topupBalance)>0||/permanent|never expires|permanen|tidak kedaluwarsa/i.test(String(sub.topupRowLabel||'')+' '+additionalText))};
  }
  function parseQuotaResponse(raw){
    if(typeof raw!=='string'||!raw.includes('"subscription"'))return null;
    for(const line of raw.split(/\r?\n/)){
      const json=line.trim().replace(/^[0-9a-f]+:/i,'');
      if(!json.startsWith('{'))continue;
      try{const d=JSON.parse(json);const q=normalizeQuota(d.subscription||d.data?.subscription);if(q)return q;}catch{}
    }return null;
  }
  function quota(){
    if(!document.body)return null;
    const panels=[...document.querySelectorAll('[role="dialog"],[data-testid*="settings"],[data-testid*="usage"],main'),document.body].filter(visible);
    for(const panel of panels){
      const lines=txt(panel).split(/\n/).map(x=>x.trim()).filter(Boolean);
      const i=lines.findIndex(x=>/^(usage|penggunaan|pemakaian|kuota token)$/i.test(x));
      if(i<0)continue;
      let block=lines.slice(i+1,i+26);
      const end=block.findIndex(x=>/^(language|appearance|meta account|redeem invite code|bahasa|tampilan|akun meta|tukarkan kode undangan)$/i.test(x));
      if(end>=0)block=block.slice(0,end);
      const split=block.findIndex(x=>/additional\s+tokens|token tambahan|additional/i.test(x));
      const weeklyLines=split<0?block:block.slice(0,split),extra=split<0?'':block.slice(split).join('\n');
      const weekly=weeklyLines.join('\n'),w=pct(weekly),a=pct(extra);
      const additionalText=clean(extra.split('\n').find(x=>/(\d+\s*%|sisa|remaining|left)/i.test(x)));
      if(w===null&&a===null&&!additionalText)continue;
      const reset=weekly.match(/(?:weekly limit resets?(?: on)?|batas mingguan diatur ulang(?: pada)?|reset mingguan)\s*([^\n]+)/i);
      const plan=weeklyLines.find(x=>/^(?:paket|free|plus|pro|plan|premium)\b/i.test(x))||'';
      return {weekly:w,additional:a,reset:clean(reset?.[0]),additionalText,plan:clean(plan),permanent:/never\s+expires|permanen|tidak kedaluwarsa|tidak pernah kedaluwarsa/i.test(extra)};
    }return null;
  }
  let quotaKey='',quotaAt=0,quotaBusy=false,quotaAttempt=0,actionId='',nextAllowed=0,lastQuota=null;
  const nativeFetch=typeof window.fetch==='function'?window.fetch.bind(window):null;
  function publishQuota(q,force=false){
    if(!q)return false;
    if(lastQuota&&!force){const merged={...lastQuota};for(const [k,v] of Object.entries(q))if(v!==null&&v!==''&&(k!=='permanent'||v===true))merged[k]=v;q=merged;}
    lastQuota=q;const key=JSON.stringify(q),now=Date.now();
    if(force||key!==quotaKey||now-quotaAt>60000){quotaKey=key;quotaAt=now;emit({type:'snapshot',quota:{...q,syncedAt:now}});}
    return true;
  }
  // Discover the named, read-only subscription action from this site's public client bundle.
  // No hardcoded action identifier, no other origin, no credentials exported to native code.
  async function discoverAction(){
    if(actionId)return actionId;
    if(!nativeFetch)return '';
    const urls=new Set([...document.querySelectorAll('script[src]')].map(e=>e.src));
    for(const p of performance.getEntriesByType('resource'))if(p.initiatorType==='script')urls.add(p.name);
    const deadline=Date.now()+20000;for(const raw of [...urls].slice(0,80)){if(Date.now()>deadline)break;
      let u;try{u=new URL(raw,location.href);}catch{continue;}
      if(u.origin!==location.origin||!u.pathname.startsWith('/_next/static/'))continue;
      try{
        const r=await nativeFetch(u.href,{cache:'force-cache',credentials:'same-origin',signal:AbortSignal.timeout(5000)});
        if(!r.ok)continue;const body=await r.text();
        const m=body.match(/["']([0-9a-f]{40,42})["'][^;\n]{0,180}["']fetchSubscriptionAction["']/);
        if(m){actionId=m[1];return actionId;}
      }catch{}
    }return '';
  }
  async function refreshQuota(manual=false){
    if(quotaBusy){if(manual)emit({type:'quotaStatus',status:'busy'});return;}if(!manual&&Date.now()<nextAllowed)return;
    quotaBusy=true;quotaAttempt=Date.now();nextAllowed=quotaAttempt+60000;
    try{
      // Existing UI data is useful even if the web action is not available.
      const domFound=publishQuota(quota());
      const id=await discoverAction();
      if(!id||!nativeFetch){nextAllowed=Date.now()+30000;if(manual)emit({type:'quotaStatus',status:domFound?'ok':'unavailable'});return;}
      const r=await nativeFetch('/',{method:'POST',credentials:'same-origin',headers:{'Accept':'text/x-component','Content-Type':'text/plain;charset=UTF-8','Next-Action':id},body:JSON.stringify([{includeAgreement:false}]),signal:AbortSignal.timeout(15000)});
      if(r.ok&&publishQuota(parseQuotaResponse(await r.text()),true)){if(manual)emit({type:'quotaStatus',status:'ok'});return;}
      if(r.status===401||r.status===403){nextAllowed=Date.now()+120000;}
      if(r.status===404||r.status===400)actionId='';
      if(manual)emit({type:'quotaStatus',status:domFound?'ok':'unavailable'});
    }catch{if(manual)emit({type:'quotaStatus',status:'unavailable'});}
    finally{quotaBusy=false;}
  }
  window.araRefreshQuota=refreshQuota;
  function approvalCards(){
    const controls=[...document.querySelectorAll('button,[role="button"]')].filter(visible);
    const allow=/^(allow(?: once| always)?|approve|approve once|accept|confirm|izinkan(?: sekali| selalu)?|setujui|konfirmasi)$/i;
    const deny=/^(deny|reject|decline|cancel|don't allow|do not allow|tolak|batal|jangan izinkan)$/i;
    const found=new Set();
    for(const b of controls){
      if(!allow.test(txt(b)))continue;
      let card=b.parentElement;
      for(let depth=0;card&&depth<5&&card!==document.body;depth++,card=card.parentElement){
        const label=(card.getAttribute('data-testid')||'')+' '+(card.getAttribute('aria-label')||'')+' '+txt(card);
        if(!/approval|permission|request access|requires? (?:your )?(?:approval|permission)|persetujuan|izin|otorisasi/i.test(label)||label.length>4500)continue;
        if([...card.querySelectorAll('button,[role="button"]')].some(x=>visible(x)&&deny.test(txt(x)))){found.add(card);break;}
      }
    }
    return [...found].filter(a=>![...found].some(b=>a!==b&&a.contains(b)));
  }
  // Visible, paired conversational choices. A pending delivery alone never qualifies.
  function decisionCards(){
    const controls=[...document.querySelectorAll('button,[role="button"]')].filter(visible);
    const yes=/^(?:ya[,\s]+(?:proses|lanjutkan|balas|setujui)|yes[,\s]+(?:process|proceed|continue|reply|approve))/i;
    const no=/^(?:tidak[,\s]+(?:biarkan|tetap|jangan)|no[,\s]+(?:leave|keep|do not|don't))/i;
    const context=/menunggu keputusan|ditahan untuk keputusan|mau saya proses|(?:pesan|message).{0,100}(?:ditahan|held)|awaiting (?:your )?decision|requires? (?:your )?decision|keep (?:it |the message )?on hold/i;
    const found=new Set();
    for(const b of controls){
      if(!yes.test(txt(b))||b.disabled||b.getAttribute('aria-disabled')==='true')continue;
      for(let card=b.parentElement,depth=0;card&&card!==document.body&&depth<8;card=card.parentElement,depth++){
        const content=txt(card);if(content.length>5000||!context.test(content))continue;
        if([...card.querySelectorAll('button,[role="button"]')].some(x=>visible(x)&&!x.disabled&&x.getAttribute('aria-disabled')!=='true'&&no.test(txt(x)))){found.add(card);break;}
      }
    }
    return [...found].filter(a=>![...found].some(b=>a!==b&&a.contains(b)));
  }
  function decisionKey(cards){
    let h=2166136261;
    for(const c of cards){const s=txt(c).slice(0,5000);for(let i=0;i<s.length;i++){h=Math.imul(h^s.charCodeAt(i),16777619);}}
    return cards.length?(h>>>0).toString(16):'';
  }
  window.araScanApprovals=()=>scan(true);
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
    const cards=approvalCards();if(cards.length)result.approvals=Math.max(result.approvals||0,cards.length);else if(!Object.prototype.hasOwnProperty.call(result,'approvals'))result.approvalUnknown=true;
    const decisions=decisionCards();result.decisionCount=decisions.length;result.decisionKey=decisionKey(decisions);
    if(Date.now()-quotaAt>10000)publishQuota(quota());
    const key=JSON.stringify(result);if(Object.keys(result).length>1&&(force||key!==last)){last=key;emit(result);}
    const msgs=[...document.querySelectorAll('[aria-label*="Assistant message" i],[data-testid*="assistant-message" i]')];
    const ids=msgs.map(e=>e.getAttribute('data-message-id')||e.getAttribute('id')||txt(e).slice(0,90)).filter(Boolean);
    if(settled&&baseline&&ids.length>baseline.length&&baseline.every((v,i)=>ids[i]===v))emit({type:'message'});
    baseline=ids;
  }
  // Observe only same-origin session and subscription responses. Do not capture tokens.
  const original=window.fetch;
  if(typeof original==='function')window.fetch=async function(...args){
    const res=await original.apply(this,args);
    try{const url=new URL(typeof args[0]==='string'?args[0]:args[0]?.url||String(args[0]),location.href);
      if(url.origin===location.origin&&res.ok&&res.headers.get('content-type')?.includes('text/x-component')){
        res.clone().text().then(raw=>publishQuota(parseQuotaResponse(raw))).catch(()=>{});
      }
      if(url.origin===location.origin&&url.pathname==='/api/session'){
        if(res.status===401){session={expired:true};scan();}
        else if(res.ok){res.clone().json().then(v=>{session={expired:false};if(typeof v.vm_state==='string')session.vmState=clean(v.vm_state);else if(typeof v.status==='string')session.vmState=clean(v.status);if(typeof v.vm_name==='string')session.vmName=clean(v.vm_name);scan();refreshQuota();}).catch(()=>{});}
      }
    }catch{}return res;
  };
  const shortcuts={chat:'hatch-chat-switcher-trigger',search:'hatch-nav-search',settings:'hatch-dock-more',quota:'hatch-dock-more'};
  window.araMuseAction=function(action){
    if(action==='decision'){const cards=decisionCards();const card=cards[cards.length-1];if(card){card.scrollIntoView({block:'center'});scan(true);return true;}scan(true);return false;}
    if(action==='approval'){
      const card=approvalCards()[0];if(card){card.scrollIntoView({block:'center'});scan(true);return true;}
      const candidates=[...document.querySelectorAll('button,[role="button"]')].filter(visible);
      const b=candidates.find(e=>/^(approvals?|persetujuan)(\s*\(?\d+\)?)?$/i.test(txt(e))||/approval/i.test(e.getAttribute('aria-label')||''));
      if(b){b.click();return true;}scan(true);return false;
    }
    if(action==='quota'){refreshQuota(true);return true;}
    const e=document.querySelector('[data-testid="'+(shortcuts[action]||'none')+'"]');
    if(e&&visible(e)){e.click();setTimeout(()=>scan(true),800);return true;}
    if(action==='quota'){scan(true);return !!quota();}return false;
  };
  function schedule(){clearTimeout(timer);timer=setTimeout(scan,700)}
  function start(){if(!document.documentElement)return;setInterval(()=>scan(true),40000);new MutationObserver(schedule).observe(document.documentElement,{childList:true,subtree:true,characterData:true});setTimeout(()=>{scan(true);settled=true;refreshQuota();},2200);setTimeout(()=>refreshQuota(),65000);}
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start,{once:true});else start();
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)refreshQuota();});
  window.addEventListener('focus',()=>refreshQuota());
})();
