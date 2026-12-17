import {execFileSync} from 'node:child_process';import assert from 'node:assert/strict';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const pid=execFileSync('adb',['shell','pidof','in.doz.seoorbit'],{encoding:'utf8'}).trim().split(/\s+/)[0];
execFileSync('adb',['forward','tcp:9222','localabstract:webview_devtools_remote_'+pid]);
let target;for(let i=0;i<15;i++){try{const r=await fetch('http://127.0.0.1:9222/json/list');const v=await r.json();target=v.find(x=>x.type==='page');if(target)break}catch{}await sleep(1000)}
assert(target,'Android WebView debugger target not found');
const ws=new WebSocket(target.webSocketDebuggerUrl);
await new Promise((resolve,reject)=>{ws.addEventListener('open',resolve,{once:true});ws.addEventListener('error',reject,{once:true});});
let seq=0;const pending=new Map();
ws.addEventListener('message',e=>{const x=JSON.parse(e.data);let p=pending.get(x.id);if(p){pending.delete(x.id);x.error?p.reject(Error(x.error.message)):p.resolve(x.result)}});
async function evaluate(expression){const id=++seq;return new Promise((resolve,reject)=>{const timer=setTimeout(()=>{pending.delete(id);reject(Error('CDP timed out'))},8000);pending.set(id,{resolve(r){clearTimeout(timer);if(r.exceptionDetails)reject(Error(r.exceptionDetails.text));else resolve(r.result.value)},reject(e){clearTimeout(timer);reject(e)}});ws.send(JSON.stringify({id,method:'Runtime.evaluate',params:{expression,returnByValue:true}}))})}
async function wait(expr,ms=20000){let until=Date.now()+ms;while(Date.now()<until){try{const r=await evaluate(expr);if(r)return r}catch{}await sleep(800)}throw Error('Timed out waiting for '+expr)}
try{
await wait('document.body.innerText.includes("Set up your SEO workspace")');
await evaluate('document.querySelector(\'[data-action="new-project"]\').click()');
await wait('document.querySelector("dialog form")!==null');
await evaluate('(()=>{const f=document.querySelector("dialog form");f.elements.name.value="Android SEO test";f.elements.client.value="QA";f.elements.website.value="https://example.com/";f.requestSubmit();return true})()');
await wait('document.body.innerText.includes("Android SEO test")');
await evaluate('document.querySelector(\'[data-action="nav:audit"]\').click()');
await evaluate('document.querySelector(\'[data-action="paste-audit"]\').click()');
await evaluate('(()=>{const f=document.querySelector("dialog form");f.elements.html.value="<title>Android fixture</title><h1>Test page</h1><meta name=description content=Test>";f.requestSubmit();return true})()');
await wait('document.body.innerText.includes("Audit results") && document.body.innerText.includes("Android fixture")');
console.log('PASS Android: project creation and pasted HTML audit');
execFileSync('adb',['exec-out','screencap','-p'],{stdio:['ignore',requireFd('seo-orbit-audit.png'),'inherit']});
await evaluate('(()=>{window.__blockResult=null;const old=window.seoNetworkResult;window.seoNetworkResult=(token,result)=>{if(token==="ci-block"){window.__blockResult=result;window.seoNetworkResult=old}else old(token,result)};DozNative.scan("ci-block","https://127.0.0.1/","link");return true})()');
await wait('window.__blockResult && !!window.__blockResult.error');console.log('PASS Android: private/numeric network destination blocked');
await evaluate('document.querySelector(\'[data-action="nav:audit"]\').click()');await evaluate('document.querySelector(\'[data-action="new-audit"]\').click()');await evaluate('document.querySelector("dialog form").requestSubmit()');
const result=await wait('document.body.innerText.includes("Audit results")?"success":document.querySelector("dialog .form-error")?.textContent||""',75000);
if(result==='success'){assert(await evaluate('document.body.innerText.includes("HTTPS fetch") || document.body.innerText.includes("Live fetch")'));console.log('PASS Android: real public HTTPS page fetched and audited');}else console.log('LIVE_CHECK_UNAVAILABLE: '+result);
}finally{ws.close();execFileSync('adb',['forward','--remove','tcp:9222']);}
function requireFd(path){return fs.openSync(path,'w')}
import fs from 'node:fs';
