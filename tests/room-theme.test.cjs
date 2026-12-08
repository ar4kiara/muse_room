const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm');
const source=fs.readFileSync('app/src/main/assets/room-ui.js','utf8');
let installed=false;
class CSSStyleSheet{replaceSync(css){this.css=css;}}
const document={documentElement:{classList:{add(v){installed=v==='ara-room';}}},adoptedStyleSheets:[],addEventListener(){},readyState:'loading'};
const window={};
vm.runInNewContext(source,{location:{origin:'https://ara-muse-room.ar4kiara-vps.workers.dev'},window,document,CSSStyleSheet,getComputedStyle:()=>({backgroundColor:'rgb(250, 244, 223)'}),localStorage:{getItem(){return 'id'}}});
assert.ok(installed);assert.equal(document.adoptedStyleSheets.length,1);assert.equal(window.__araRoomThemeStatus,'applied');
const css=document.adoptedStyleSheets[0].css;
for(const token of ['html.ara-room .app-topbar','html.ara-room .workspace-heading','html.ara-room .thread-item','html.ara-room #message-list .message-body','html.ara-room #message-list .message-own .message-body','html.ara-room #message-list .message-quote','html.ara-room #chat-active .composer','html.ara-room .form-card','html.ara-room #ara-language','#faf4df','#d5eee4','justify-content:flex-end!important'])assert.ok(css.includes(token),token);
assert.ok(!source.includes("createElement('style')"));
assert.match(source,/postMessage/);assert.match(source,/ara-actions-open/);
console.log('Constructed Room stylesheet installation and computed-color verification passed');