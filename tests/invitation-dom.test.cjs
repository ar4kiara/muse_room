// Run with Node 22+ and jsdom installed (npm install --no-save jsdom).
const {JSDOM}=require('jsdom'),assert=require('node:assert/strict'),fs=require('node:fs');
const script=fs.readFileSync('app/src/main/assets/invitation.js','utf8');
function fixture(html,path='/'){
 const dom=new JSDOM(html,{url:'https://muse.ai'+path,runScripts:'outside-only'});
 const w=dom.window,d=w.document,fn=w.eval(script);
 let clicks=0,ready='complete';
 w.HTMLElement.prototype.getClientRects=()=>[1];
 Object.defineProperty(d,'readyState',{get:()=>ready});
 d.addEventListener('click',e=>{e.preventDefault();clicks++});
 return {d,w,run:mode=>fn(mode,'sample',w.location.href,true),load:v=>ready=v,clicks:()=>clicks};
}
const field='<textarea placeholder="Message"></textarea>';
const form=b=>'<form><section data-testid="composer-input">'+field+'</section>'+b+'</form>';
for(const html of [
 form('<button aria-label="Send message (Enter)"></button>'),
 form('<button data-testid="chat_send_button"></button>'),
 form('<button type="submit"><svg></svg></button>'),
 form('<button><svg><title>Kirim pesan</title></svg></button>'),
 '<main><section data-testid="composer-input">'+field+'</section><aside><button><span data-pel-click="chat_send_message"></span></button></aside></main>'
]){
 const f=fixture(html);
 f.load('loading');assert.equal(f.run('check'),'loading');
 f.load('complete');assert.equal(f.run('check'),'ready');
 assert.equal(f.run('fill'),'filled');
 assert.equal(f.run('send'),'clicked',html);assert.equal(f.run('send'),'duplicate');assert.equal(f.clicks(),1);
 f.w.close();
}
for(const control of ['<button aria-label="Voice" type="submit"></button>','<button title="Upload"></button>','<button type="submit" formaction="/other"></button>','<button aria-label="Stop" data-testid="send-button"></button>','<button aria-label="Kirim"></button><button aria-label="Send"></button>']){
 const f=fixture(form(control));
 assert.equal(f.run('fill'),'filled');assert.notEqual(f.run('send'),'clicked');assert.equal(f.clicks(),0);f.w.close();
}
const f=fixture(form(''));
assert.equal(f.run('fill'),'filled');assert.equal(f.run('send'),'missing');
f.d.querySelector('form').insertAdjacentHTML('beforeend','<button disabled aria-label="Kirim pesan"></button>');
assert.equal(f.run('send'),'disabled');f.d.querySelector('button').disabled=false;
assert.equal(f.run('send'),'clicked');assert.equal(f.clicks(),1);f.w.close();
for(const [path,expected] of [['/login','login'],['/chat?share=yes','changed'],['/home','ready']]){
 const x=fixture(form(''),path);assert.equal(x.run('check'),expected);x.w.close();
}
const old=fixture(form(''));old.d.querySelector('textarea').value='old';assert.equal(old.run('fill'),'occupied');old.w.close();
console.log('PASS invitation loading, delayed control, sibling, form, icon, duplicate, unrelated actions, login, draft');
