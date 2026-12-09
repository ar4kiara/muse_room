const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const base='app/src/main/';
const source=fs.readFileSync(base+'assets/muse-observer.js','utf8');
const java=fs.readFileSync(base+'java/com/ara/musestudio/MainActivity.java','utf8');
const manifest=fs.readFileSync(base+'AndroidManifest.xml','utf8');
const html=fs.readFileSync(base+'assets/dashboard.html','utf8');
assert.match(java,/MAX_WARM=3, MAX_PINNED=9/);assert.match(java,/if\(!retained\(muse\)\)muse.onPause/);
assert.match(java,/stopService\(new Intent\(this,KeepAliveService.class\)\)/);
assert.match(manifest,/foregroundServiceType="specialUse"/);assert.match(manifest,/stopWithTask="false"/);
assert.match(html,/data-action="keepSlot"/);assert.match(html,/data-action="keepToggle"/);
function elem(text,label=''){return {innerText:text,getClientRects:()=>[1],getAttribute:n=>n==='aria-label'?label:'',querySelectorAll:()=>[],contains:()=>false,parentElement:null};}
const yes=elem('Allow once'),no=elem('Deny'),card=elem('Permission required. Allow once Deny','permission request'),body=elem('');yes.parentElement=no.parentElement=card;card.parentElement=body;card.querySelectorAll=()=>[yes,no];
const plainYes=elem('Confirm'),plainNo=elem('Cancel'),plain=elem('Delete profile Confirm Cancel');plainYes.parentElement=plainNo.parentElement=plain;plain.parentElement=body;plain.querySelectorAll=()=>[plainYes,plainNo];
const sandbox={window:{AraMuse:{postMessage(){}},addEventListener(){}},document:{readyState:'loading',addEventListener(){},body,querySelectorAll:()=>[yes,no,plainYes,plainNo]},location:{origin:'https://muse.ai'}};
vm.createContext(sandbox);vm.runInContext(source.replace(/\}\)\(\);\s*$/,'globalThis.check=approvalCards;})();'),sandbox);
assert.equal(sandbox.check().length,1);assert.equal(sandbox.check()[0],card);
console.log('Keep-alive wiring and conservative approval detection fixtures passed.');
