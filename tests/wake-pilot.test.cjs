const fs=require('node:fs'),assert=require('node:assert/strict');
const root='app/src/main/java/com/ara/musestudio/';
const pilot=fs.readFileSync(root+'WakePilot.java','utf8'),main=fs.readFileSync(root+'MainActivity.java','utf8'),service=fs.readFileSync(root+'KeepAliveService.java','utf8');
assert.match(pilot,/mailbox\?status=pending&limit=20/);assert.match(pilot,/ownerId.equals\(m.optString\("sender_id"\)\)/);
assert.match(pilot,/System.currentTimeMillis\(\)-created<20000/);
assert.match(pilot,/if\(!state.contains\(k\)\)/);
assert.match(pilot,/putLong\(k,seq\).*?browser.run\(profile/s);
assert.match(pilot,/setInstanceFollowRedirects\(false\)/);
assert.doesNotMatch(pilot,/\/chat\/stream|\/messages.*ack|autoApprove/);
assert.match(main,/wakePilotEnabled\(\)/);assert.match(service,/wakePilot.poll\(\)/);
console.log('Auto Wake opt-in, owner scope, grace and durable one-attempt wiring checks passed.');

const vm=require('node:vm'),html=fs.readFileSync('app/src/main/assets/dashboard.html','utf8');
const start=html.indexOf('function wakePilotPanel('),end=html.indexOf('function renderSessions(){',start);
assert.ok(start>=0&&end>start);const ctx={esc:s=>String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;')};vm.createContext(ctx);vm.runInContext(html.slice(start,end),ctx);
const unlinked=ctx.wakePilotPanel({accounts:[{id:'one',label:'Ra-Eye',agent:''}],wakePilotId:'',wakePilotStatus:'Nonaktif'});
assert.match(unlinked,/data-action="wakePilot"/);assert.match(unlinked,/Aktifkan Auto Wake/);
assert.match(ctx.wakePilotPanel({accounts:[],wakePilotId:''}),/Aktifkan Auto Wake/);
const enabled=ctx.wakePilotPanel({accounts:[{id:'one',label:'Ra-Eye',agent:'raeye'}],wakePilotId:'one',wakePilotStatus:'Siap'});
assert.match(enabled,/Matikan/);assert.match(enabled,/Ra-Eye → raeye/);assert.match(enabled,/Siap/);
assert.match(main,/loadWakeAgent\(ids.get\(selected\[0\]\)\)/);assert.match(pilot,/activePilotAgents\(String cookie\)/);
assert.match(pilot,/request\(ROOM,"\/api\/v1\/principals",cookie,null\)/);
console.log('Auto Wake panel remains available with unmapped profiles and uses existing Room directory.');

const browser=fs.readFileSync(root+'WakeBrowser.java','utf8');
assert.match(browser,/WebViewCompat.setProfile\(w,profile\)/);assert.match(browser,/https:\/\/muse.ai\/robots.txt/);assert.match(browser,/credentials:'same-origin'/);assert.match(browser,/fetch\('\/api\/hatch\/vm\/wake'/);assert.doesNotMatch(browser,/setUserAgentString|addJavascriptInterface|CookieManager/);assert.match(pilot,/browser_denied_/);assert.doesNotMatch(pilot,/request\(MUSE,/);console.log('Browser wake uses existing profile, bounded lifecycle, denial pause and no native Muse POST.');
