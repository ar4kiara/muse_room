(() => {
  'use strict';
  const pairing=typeof amsPairing!=='undefined'&&!!amsPairing;
  if(location.origin!=='https://muse.ai'||(!pairing&&window.__araObserverInstalled))return;
  const bridge=window.AraQuota||window.AraMuse;if(!bridge&&!pairing)return;
  if(!pairing)window.__araObserverInstalled=true;
  const emit=(data)=>{try{bridge.postMessage(JSON.stringify(data))}catch{}};
  const txt=e=>(e?.innerText||'').trim();
  let last='',timer=0,baseline=null,settled=false,session={};
  const clean=s=>String(s||'').trim().slice(0,160);
  const clamp=v=>typeof v==='number'&&Number.isFinite(v)?Math.max(0,Math.min(100,Math.round(v))):null;
  const pct=s=>{const m=String(s||'').match(/(\d{1,3})\s*%\s*(?:used|terpakai|digunakan|pemakaian)/i);return m?clamp(Number(m[1])):null};
  function visible(e){return e&&e.getClientRects().length>0}
  function normalizeQuota(sub){
    if(!sub||typeof sub!=='object')return null;
    const usage=sub.usage||{};
    const u={percentUsed:usage.percentUsed??usage.percent_used,resetsAt:usage.resetsAt??usage.resets_at};
    sub={...sub,usageRowValueLabel:sub.usageRowValueLabel??sub.usage_row_value_label,
      topupTotal:sub.topupTotal??sub.topup_total,topupBalance:sub.topupBalance??sub.topup_balance,
      topupRowValueLabel:sub.topupRowValueLabel??sub.topup_row_value_label,statusSubtitle:sub.statusSubtitle??sub.status_subtitle};
    const weekly=clamp(u.percentUsed)??pct(sub.usageRowValueLabel)??(/^\s*\d{1,3}\s*%\s*$/.test(sub.usageRowValueLabel)?clamp(parseInt(sub.usageRowValueLabel,10)):null);
    let additional=pct(sub.topupRowValueLabel);
    if(additional===null&&typeof sub.topupTotal==='number'&&sub.topupTotal>0&&typeof sub.topupBalance==='number')additional=clamp(100*(1-sub.topupBalance/sub.topupTotal));
    const additionalText=clean(sub.topupRowValueLabel);
    if(weekly===null&&additional===null&&!additionalText)return null;
    let reset=clean(sub.statusSubtitle);
    if(!reset&&Number(u.resetsAt)>0){const d=new Date(Number(u.resetsAt)*1000);if(Number.isFinite(d.getTime()))reset=d.toLocaleDateString('id-ID',{day:'numeric',month:'short'});}
    return {weekly,additional,resetAt:Number(u.resetsAt)>0?Number(u.resetsAt)*1000:0,reset,additionalText,plan:clean(sub.usageRowLabel||sub.tier?.name),permanent:!!(/permanent|never expires|permanen|tidak kedaluwarsa/i.test(String(sub.topupRowLabel||'')+' '+additionalText))};
  }
  function parseQuotaResponse(raw){
    if(typeof raw!=='string'||!raw.includes('"subscription"'))return null;
    for(const line of raw.split(/\r?\n/)){
      const json=line.trim().replace(/^[0-9a-f]+:/i,'');
      if(!json.startsWith('{'))continue;
      try{const d=JSON.parse(json);const q=normalizeQuota(d.subscription||d.data?.subscription||d.result?.subscription);if(q)return q;}catch{}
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
    if(force||key!==quotaKey){quotaKey=key;quotaAt=now;emit({type:'snapshot',quota:force?{...q,syncedAt:now,source:'server'}:{...q,observedAt:now,source:'page'}});}
    return true;
  }
  // Discover the named, read-only subscription action from this site's public client bundle.
  // No hardcoded action identifier, no other origin, no credentials exported to native code.
  async function discoverAction(scripts=document.querySelectorAll('script[src]')){
    if(actionId)return actionId;
    if(!nativeFetch)return '';
    const urls=new Set([...scripts].map(e=>e.src));
    for(const p of performance.getEntriesByType('resource'))if(p.initiatorType==='script')urls.add(p.name);
    const deadline=Date.now()+16000;for(const raw of [...urls].sort((a,b)=>Number(/page-|layout-/.test(b))-Number(/page-|layout-/.test(a)))){if(Date.now()>deadline)break;
      let u;try{u=new URL(raw,location.href);}catch{continue;}
      if(u.origin!==location.origin||!u.pathname.startsWith('/_next/static/'))continue;
      try{
        const r=await nativeFetch(u.href,{cache:'force-cache',redirect:'error',credentials:'same-origin',signal:AbortSignal.timeout(5000)});
        if(!r.ok)continue;const body=await r.text();
        const m=body.match(/["']([0-9a-f]{40,42})["'][^;\n]{0,180}["']fetchSubscriptionAction["']/);
        if(m){actionId=m[1];return actionId;}
      }catch{}
    }return '';
  }
  // Only the isolated batch view exposes AraQuota. Never dispatch review actions here.
  let observed=null;
  async function readSubscription(id){
    let failure='format';
    const path=location.pathname||'/';
    for(const route of new Set([path,'/'])){
      const r=await nativeFetch(route,{method:'POST',mode:'same-origin',redirect:'error',credentials:'same-origin',cache:'no-store',
        headers:{Accept:'text/x-component','Content-Type':'text/plain;charset=UTF-8','Next-Action':id},
        body:JSON.stringify([{includeAgreement:false}]),signal:AbortSignal.timeout(9000)});
      if([401,403,429].includes(r.status))throw Error(String(r.status));
      if(!r.ok){failure='http'+r.status;continue}
      const q=parseQuotaResponse(await r.text());
      if(q)return {q};
    }
    return {failure};
  }
  async function quotaOnly(){
    let id=window.__araAction||'',q=observed,status='action',sessionInfo={};
    try{
      const r=await nativeFetch('/api/session?vm_state=live',{headers:{'x-app-id':'hatch-web'},credentials:'same-origin',redirect:'error',cache:'no-store',signal:AbortSignal.timeout(6000)});
      if([401,403,429].includes(r.status)){emit({status:String(r.status)});return;}
      if(r.ok){const d=await r.json();if(d.vm_id||d.vmId||d.user?.id)sessionInfo={verified:true,vmState:clean(d.vm_state||'')};}
    }catch{}
    try{
      q=observed;
      if(!q&&/^[0-9a-f]{40,42}$/.test(id)){
        const v=await readSubscription(id);q=v.q;status=v.failure;
      }
      if(!q&&!observed){
        const next=await discoverAction();
        if(next&&next!==id){
          id=next;const v=await readSubscription(id);q=v.q;status=v.failure;
        }
      }
    }catch(e){status=['401','403','429'].includes(e.message)?e.message:'network'}
    if(['401','403','429'].includes(status)){emit({...sessionInfo,status:status==='401'?'quota401':status});return}
    q=q||observed;
    let fallback=null;
    if(!q)try{fallback=quota()}catch{}
    const report={...sessionInfo};
    try{
      const pending=pendingApprovals(),cards=approvalCards();
      const banner=[...document.querySelectorAll(BACKGROUND_CARD+" button")].some(b=>clickable(b)&&REVIEW.test(buttonLabel(b)));
      if(pending!==null||cards.length||banner){
        report.approvals=pending===null?Math.max(cards.length,banner?1:0):pending.length;
        report.approvalScope=pending===null?'visible':'loaded';
      }
      report.decisionCount=decisionCards().length;
    }catch{}
    if(q)emit({...report,quota:{...q,source:'server'},actionId:id});
    else if(fallback)emit({...report,quota:{...fallback,source:'page',observedAt:Date.now()},status:'page'});
    else emit({...report,status:status||'format'});
  }
  async function refreshQuota(manual=false){
    if(quotaBusy){if(manual)emit({type:'quotaStatus',status:'busy'});return;}if(!manual&&Date.now()<nextAllowed)return;
    quotaBusy=true;quotaAttempt=Date.now();nextAllowed=quotaAttempt+60000;
    try{
      // Existing UI data is useful even if the web action is not available.
      const domFound=publishQuota(quota());
      const id=await discoverAction();
      if(!id||!nativeFetch){nextAllowed=Date.now()+30000;if(manual)emit({type:'quotaStatus',status:domFound?'page':'unavailable'});return;}
      const result=await readSubscription(id);
      if(result.q&&publishQuota(result.q,true)){if(manual)emit({type:'quotaStatus',status:'ok'});return;}
      if(['http404','http400'].includes(result.failure))actionId='';
      if(manual)emit({type:'quotaStatus',status:domFound?'page':'unavailable'});
    }catch{if(manual)emit({type:'quotaStatus',status:'unavailable'});}
    finally{quotaBusy=false;}
  }
  if(!pairing&&!window.AraQuota)window.araRefreshQuota=refreshQuota;
  // Read only the current, already-loaded approval data. Inspired by
  // homieyangg/muse-auto-approve (MIT); see bundled THIRD_PARTY_NOTICES.md.
  const APPROVAL_CARD='[data-testid="hatch-inline-approval-card"]';
  const BACKGROUND_CARD=APPROVAL_CARD+'[data-hatch-background-approval-surface="true"]';
  const BUTTONS='button,[role="button"]';
  const clickable=e=>visible(e)&&!e.disabled&&e.getAttribute('aria-disabled')!=='true';
  const buttonLabel=e=>(txt(e)||e.getAttribute('aria-label')||'').replace(/\s+/g,' ').trim();
  const APPROVAL_TAB=/^(?:approvals?|persetujuan|izin|核可工具|批准|承認(?:待ち)?)(?:\s*\(?\d+\)?)?$/i;
  const REVIEW=/^(?:review|tinjau|periksa|核閱|檢閱|查看|確認)(?:\s*\(?\d+\)?)?$/i;
  const DENY=/^(?:deny|reject|decline|don't allow|do not allow|tolak|jangan izinkan|拒絕|拒绝|不允許|不允许|許可しない)$/i;
  const ONCE=/^(?:allow(?: once| this time)?|izinkan(?: sekali| kali ini)?|允許(?:一次|本次)?|允许(?:一次|本次)?|許可する|一度だけ許可する)$/i;
  const isApproval=a=>a&&typeof a==='object'&&typeof a.approvalId==='string'&&/^[A-Za-z0-9_-]{1,160}$/.test(a.approvalId);
  function fiberOf(e){if(!e)return null;const k=Object.keys(e).find(k=>k.startsWith('__reactFiber$'));return k?e[k]:null;}
  function currentFiber(f){
    const chain=[];for(let p=f;p&&chain.length<150;p=p.return)chain.push(p);
    if(!chain.length||chain[chain.length-1].return)return null;
    let root=chain.pop(),cur=root.stateNode?.current;
    if(cur!==root&&cur!==root.alternate)return null;
    let steps=0;while(chain.length){const next=chain.pop();let match=null;for(let c=cur.child;c&&++steps<20000;c=c.sibling){if(c===next||c===next.alternate){match=c;break;}}if(!match)return null;cur=match;}
    return cur;
  }
  function approvalProps(f){
    let p=f?.memoizedProps;
    if(!p||typeof p!=='object')return [];
    for(const v of Object.values(p)){if(isApproval(v))return [v];if(Array.isArray(v)&&v.length&&v.every(isApproval))return v;}
    return [];
  }
  function nearestApprovals(e){
    for(let f=currentFiber(fiberOf(e)),i=0;f&&i<14;f=f.return,i++){const a=approvalProps(f);if(a.length)return a;}
    return [];
  }
  let queryClient=null,lastClientSearch=0,pendingAt=0;
  function pendingApprovals(){
    try{
      if(!queryClient&&Date.now()-lastClientSearch>15000){
        lastClientSearch=Date.now();let root=currentFiber(fiberOf(document.querySelector('[data-testid]')||document.body));
        while(root?.return)root=root.return;
        const stack=root?[root]:[];
        for(let n=0;stack.length&&n<25000;n++){
          const f=stack.pop(),v=f.memoizedProps?.value;
          if(typeof v?.getQueryCache==='function'){queryClient=v;break;}
          if(f.sibling)stack.push(f.sibling);if(f.child)stack.push(f.child);
        }
      }
      const hits=queryClient?.getQueryCache().getAll().filter(q=>Array.isArray(q.state?.data?.pending)&&Array.isArray(q.state.data.recent))||[];
      // Refuse ambiguous/stale shapes; never treat missing data as zero.
      if(hits.length!==1)return null;
      const q=hits[0],raw=q.state.data.pending;
      if(q.state.status!=='success'||q.state.fetchStatus==='fetching'||raw.length>500||!raw.every(isApproval))return null;
      if(!(q.state.dataUpdatedAt>0)||Date.now()-q.state.dataUpdatedAt>120000)return null;
      pendingAt=q.state.dataUpdatedAt;const pending=raw.filter(a=>!a.decidedAtMs);
      if(new Set(pending.map(a=>a.approvalId)).size!==pending.length)return null;
      return pending;
    }catch{queryClient=null;return null;}
  }
  function approvalCards(){
    const marked=[...document.querySelectorAll(APPROVAL_CARD)].filter(c=>visible(c)&&c.getAttribute('data-hatch-background-approval-surface')!=='true');
    const found=new Set(marked.filter(c=>[...c.querySelectorAll(BUTTONS)].some(b=>clickable(b)&&(DENY.test(buttonLabel(b))||b.getAttribute('data-hatch-approval-primary-action')==='true'))));
    // Fallback for review/count only, never for automatic approval.
    for(const b of [...document.querySelectorAll(BUTTONS)].filter(clickable)){
      if(!ONCE.test(buttonLabel(b))||marked.some(c=>c.contains(b)))continue;
      for(let c=b.parentElement,i=0;c&&c!==document.body&&i<5;c=c.parentElement,i++){
        const label=(c.getAttribute('data-testid')||'')+' '+txt(c);
        if(label.length>1500)break;
        if(/approval|permission|website|request access|persetujuan|izin|otorisasi/i.test(label)&&[...c.querySelectorAll(BUTTONS)].some(x=>clickable(x)&&DENY.test(buttonLabel(x)))){found.add(c);break;}
      }
    }
    return [...found].filter(a=>![...found].some(b=>a!==b&&a.contains(b)));
  }
  // Exact, public DNS name only. No IP, wildcard, URL, port, path or subdomain matching.
  const validHost=s=>typeof s==='string'&&s.length<=253&&/^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/.test(s)&&!/(?:^|\.)(?:local|internal|localhost|test|invalid|example|onion)$/.test(s);
  const risk=/\b(?:upload|download|send|post|publish|edit|write|delete|remove|pay|payment|purchase|checkout|buy|order|transfer|credential|password|secret|token|login|sign in|share|submit|install|grant|permission change|all web access|all actions)\b|unggah|unduh|kirim|hapus|bayar|beli|kata sandi|kredensial|bagikan|semua akses/i;
  function plainSite(a){
    if(!isApproval(a)||a.decidedAtMs||!validHost(a.host)||typeof a.policySubject!=='string'||a.policySubject.length>160)return null;
    // A policy or presentation that exposes actions, purchase, payment or uploads is never a website visit.
    const policy=a.policySubject;
    if(!/^(?:web|website|browser|network|egress|site|domain)(?:[._:-](?:access|open|visit|browse|site|domain|website|web|network)){1,4}$/i.test(policy))return null;
    const p=a.serverPresentation;
    if(!p||!Array.isArray(p.decisionOptions)||p.decisionOptions.length>8)return null;
    if(Object.keys(a).some(k=>/purchase|payment|checkout/i.test(k)&&a[k]!=null&&a[k]!==false&&a[k]!=='')||
       Object.keys(p).some(k=>/purchase|payment|checkout/i.test(k)&&p[k]!=null&&p[k]!==false&&p[k]!=='')||
       risk.test(String(p.payloadType||'')+' '+String(a.payloadPreview||'')))return null;
    return {id:a.approvalId,host:a.host,policy};
  }
  function safeOneTimeButton(card,a){
    if(!card.matches(APPROVAL_CARD)||card.getAttribute('data-hatch-approval-surface')!=='chat'||card.getAttribute('data-hatch-background-approval-surface')==='true')return null;
    const meta=plainSite(a);if(!meta)return null;
    const t=txt(card),first=t.split(/\n/)[0]?.trim()||'';
    if(t.length>900||risk.test(t)||!new RegExp('^(?:access|open|visit|browse|akses|buka|kunjungi)\\s+(?:https://)?'+meta.host.replace(/\./g,'\\.')+'/?\\s*[?？]?$', 'i').test(first))return null;
    const bs=[...card.querySelectorAll(BUTTONS)].filter(clickable);
    if(!bs.some(b=>DENY.test(buttonLabel(b))))return null;
    const targets=bs.filter(b=>ONCE.test(buttonLabel(b))&&b.getAttribute('data-hatch-approval-primary-action')==='true');
    if(targets.length!==1)return null;
    const b=targets[0];let key='';
    for(let f=currentFiber(fiberOf(b)),i=0;f&&i<24;f=f.return,i++){if(typeof f.key==='string'&&f.key.includes('-cta-')){key=f.key;break;}if(approvalProps(f).length)break;}
    const m=key.match(/^(.+)-cta-(\d+)-allow_once$/);
    const o=m&&m[1]===meta.id?a.serverPresentation.decisionOptions[Number(m[2])]:null;
    if(!o||o.kind!=='allow_once'||o.label?.kind!=='allow_once'||(o.label?.scope!=null&&o.label.scope!==''))return null;
    return b;
  }
  function verifiedCandidate(card,pending){
    const local=nearestApprovals(card);
    if(!pending||local.length!==1)return null;
    const a=local[0],m=plainSite(a);if(!m)return null;
    const other=pending.find(x=>x.approvalId===m.id),n=plainSite(other);
    if(!n||n.host!==m.host||n.policy!==m.policy)return null;
    if(JSON.stringify(a.serverPresentation.decisionOptions)!==JSON.stringify(other.serverPresentation.decisionOptions))return null;
    const button=safeOneTimeButton(card,a);return button?{...m,button}:null;
  }
  // The private invitation WebView runs this closure without a telemetry bridge.
  if(pairing){
    const host=amsPairing.host;
    if(!validHost(host)||!/^\/(?:chat(?:\/[\w-]+)?|c\/[\w-]+|app|home)?\/?$/.test(location.pathname)||
       /share|group|invite|public|recipient/i.test(location.search+location.hash)||
       document.querySelector('[data-testid*="group-chat"],[data-testid*="shared-chat"]'))return 'unknown';
    const pending=pendingApprovals(),cards=approvalCards();
    if(amsPairing.before){
      document.__amsPriorIds=pending?.map(a=>a.approvalId)??null;
      return 'baseline';
    }
    const prior=document.__amsPriorIds;
    if(amsPairing.allow&&Array.isArray(prior)&&pending?.length===1&&cards.length===1&&
       !prior.includes(pending[0].approvalId)&&pendingAt>=amsPairing.sent&&pendingAt<=Date.now()){
      const c=verifiedCandidate(cards[0],pending);
      if(c&&c.host===host&&!document.__amsPairAttempt){
        document.__amsPairAttempt=true;
        c.button.click();
        return 'allowed';
      }
    }
    if(cards.length||pending?.length)return 'permission';
    const buttons=[...document.querySelectorAll(BUTTONS)].filter(clickable);
    const later=/^(?:nanti(?: saja)?|tidak sekarang|later|not now|maybe later|cancel|batal)[.!]?$/i;
    for(const b of buttons){
      if(!later.test(buttonLabel(b)))continue;
      for(let c=b.parentElement,n=0;c&&c!==document.body&&n<5;c=c.parentElement,n++){
        const t=txt(c);
        if(t.length<1500&&/sambung|hubung|connect|pairing|AgentPeerChat/i.test(t)&&
            [...c.querySelectorAll(BUTTONS)].some(x=>x!==b&&clickable(x)&&/lanjut|sambung|hubung|continue|connect/i.test(buttonLabel(x))))return 'decision';
      }
    }
    const answers=[...document.querySelectorAll('[aria-label*="Assistant message" i],[data-testid*="assistant-message" i]')];
    const lastText=txt(answers.at(-1));
    if(/sambung|hubung|connect|pairing|AgentPeerChat/i.test(lastText)&&/lanjut|continue|sekarang|now/i.test(lastText)&&/nanti|later|not now/i.test(lastText))return 'decision';
    return 'waiting';
  }
  const attempted=new Set();
  if(!window.AraQuota)window.araApproveTrusted=function(id,host,policy){
    if(location.origin!=='https://muse.ai'||attempted.has(id))return false;
    const candidates=approvalCards().map(c=>verifiedCandidate(c,pendingApprovals())).filter(Boolean);
    const matches=candidates.filter(x=>x.id===id&&x.host===host&&x.policy===policy);
    if(matches.length!==1||!clickable(matches[0].button))return false;
    attempted.add(id);matches[0].button.click();return true;
  };
  let lastNavAt=0;
  function approvalReview(){
    const cards=approvalCards();const panel=document.querySelector('[data-testid="hatch-status-panel-sliding-surface"]');
    const review=[...document.querySelectorAll(BACKGROUND_CARD+' button')].find(b=>clickable(b)&&REVIEW.test(buttonLabel(b)));
    const tab=[...document.querySelectorAll('button[aria-pressed]')].find(b=>clickable(b)&&APPROVAL_TAB.test(b.getAttribute('aria-label')||buttonLabel(b)));
    // Prefer the off-screen Review banner and the actual Approvals tab.
    if(review){if(Date.now()-lastNavAt>1800){lastNavAt=Date.now();review.click();}return false;}
    if(tab&&tab.getAttribute('aria-pressed')!=='true'){if(Date.now()-lastNavAt>1800){lastNavAt=Date.now();tab.click();}return false;}
    if(tab&&tab.getAttribute('aria-pressed')==='true'){scan(true);return true;}
    const pending=pendingApprovals();
    const avatar=document.querySelector('[data-hatch-avatar-interaction="true"]');
    if((!cards.length||(pending&&pending.length>cards.length))&&!visible(panel)&&!tab&&clickable(avatar)){
      if(Date.now()-lastNavAt>1800){lastNavAt=Date.now();avatar.click();}return false;
    }
    if(cards.length){cards[0].scrollIntoView({block:'center'});scan(true);return true;}
    return false;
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
  if(!window.AraQuota)window.araScanApprovals=()=>scan(true);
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
    const cards=approvalCards(),pending=pendingApprovals();
    if(pending!==null){if(pending.length<=50){result.pendingIds=pending.map(a=>a.approvalId);result.pendingAt=pendingAt;}result.approvals=pending.length;result.approvalScope='loaded';let h=2166136261;for(const ch of pending.map(a=>a.approvalId).sort().join('|'))h=Math.imul(h^ch.charCodeAt(0),16777619);result.approvalKey=(h>>>0).toString(16);}
    else if(cards.length){result.approvals=Math.max(result.approvals||0,cards.length);result.approvalScope='visible';}
    else if(Object.prototype.hasOwnProperty.call(result,'approvals'))result.approvalScope='panel';
    else result.approvalUnknown=true;
    result.approvalCandidates=cards.map(c=>verifiedCandidate(c,pending)).filter(Boolean).slice(0,12).map(({id,host,policy})=>({id,host,policy}));
    const decisions=decisionCards();result.decisionCount=decisions.length;result.decisionKey=decisionKey(decisions);
    if(Date.now()-quotaAt>10000)publishQuota(quota());
    const key=JSON.stringify(result);if(Object.keys(result).length>1&&(force||key!==last)){last=key;emit(result);}
    const msgs=[...document.querySelectorAll('[aria-label*="Assistant message" i],[data-testid*="assistant-message" i]')];
    const ids=msgs.map(e=>e.getAttribute('data-message-id')||e.getAttribute('id')||txt(e).slice(0,90)).filter(Boolean);
    if(settled&&baseline&&ids.length>baseline.length&&baseline.every((v,i)=>ids[i]===v))emit({type:'message'});
    baseline=ids;
  }
  if(window.AraQuota){
    if(nativeFetch)window.fetch=async function(...args){
      const res=await nativeFetch(...args);
      try{
        if(res.ok&&new URL(res.url,location.href).origin===location.origin&&res.headers.get('content-type')?.includes('text/x-component'))
          res.clone().text().then(raw=>{observed=parseQuotaResponse(raw)||observed}).catch(()=>{});
      }catch{}
      return res;
    };
    const begin=()=>setTimeout(quotaOnly,2200);
    if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',begin,{once:true});else begin();
    return;
  }
  // Observe only same-origin session and subscription responses. Do not capture tokens.
  const original=window.fetch;
  if(typeof original==='function')window.fetch=async function(...args){
    const res=await original.apply(this,args);
    try{const url=new URL(typeof args[0]==='string'?args[0]:args[0]?.url||String(args[0]),location.href);
      if(url.origin===location.origin&&res.ok&&res.headers.get('content-type')?.includes('text/x-component')){
        res.clone().text().then(raw=>publishQuota(parseQuotaResponse(raw),true)).catch(()=>{});
      }
      if(url.origin===location.origin&&url.pathname==='/api/session'){
        if(res.status===401){session={expired:true,sessionAt:Date.now()};scan();}
        else if(res.ok){res.clone().json().then(v=>{session={expired:false,sessionAt:Date.now(),verified:!!(v.vm_id||v.vmId||v.user?.id)};if(typeof v.vm_state==='string')session.vmState=clean(v.vm_state);else if(typeof v.status==='string')session.vmState=clean(v.status);if(typeof v.vm_name==='string')session.vmName=clean(v.vm_name);scan();refreshQuota();}).catch(()=>{});}
      }
    }catch{}return res;
  };
  const shortcuts={chat:'hatch-chat-switcher-trigger',search:'hatch-nav-search',settings:'hatch-dock-more',quota:'hatch-dock-more'};
  window.araMuseAction=function(action){
    if(action==='decision'){const cards=decisionCards();const card=cards[cards.length-1];if(card){card.scrollIntoView({block:'center'});scan(true);return true;}scan(true);return false;}
    if(action==='approval')return approvalReview();
    if(action==='quota'){refreshQuota(true);return true;}
    const e=document.querySelector('[data-testid="'+(shortcuts[action]||'none')+'"]');
    if(e&&visible(e)){e.click();setTimeout(()=>scan(true),800);return true;}
    if(action==='quota'){scan(true);return !!quota();}return false;
  };
  function schedule(){clearTimeout(timer);timer=setTimeout(scan,700)}
  function start(){if(!document.documentElement)return;setInterval(()=>scan(true),15000);new MutationObserver(schedule).observe(document.documentElement,{childList:true,subtree:true,characterData:true});setTimeout(()=>{scan(true);settled=true;refreshQuota();},2200);setTimeout(()=>refreshQuota(),65000);}
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start,{once:true});else start();
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)refreshQuota();});
  window.addEventListener('focus',()=>refreshQuota());
})();

