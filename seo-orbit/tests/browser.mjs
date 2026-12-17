import {createRequire} from 'node:module';const {chromium}=createRequire(import.meta.url)('playwright');
import assert from 'node:assert/strict';import fs from 'node:fs';
import {makeXlsx} from '../web/xlsx.js';
const browser=await chromium.launch({headless:true,args:['--no-sandbox']});
const ctx=await browser.newContext({viewport:{width:390,height:844},deviceScaleFactor:1,isMobile:true,hasTouch:true,acceptDownloads:true});
const p=await ctx.newPage();const errors=[];p.on('pageerror',e=>errors.push(e.message));p.on('dialog',d=>d.accept());
const click=async(a,id)=>p.locator('[data-action="'+a+'"]'+(id?'[data-id="'+id+'"]':'')).first().click(),fill=async(n,v)=>p.locator('dialog [name="'+n+'"]').fill(v),submit=async()=>{await p.locator('dialog [type=submit]').click();await p.locator('dialog').waitFor({state:'hidden'});};
const fixture='<!doctype html><html><head><title>Fixture SEO page</title><meta name="description" content="A useful description"><link rel="canonical" href="https://example.com/"><meta name="viewport" content="width=device-width"><script type="application/ld+json">{}<\/script></head><body><h1>Example page</h1><img src="a.jpg"><a href="/target">Internal link</a></body></html>';
try {
 await p.goto('http://127.0.0.1:8765');await p.getByText('Set up your SEO workspace').waitFor();
 await click('new-project');await fill('name','SEO Demo');await fill('client','Demo Client');await fill('website','https://example.com/');await submit();
 await click('nav:audit');await click('paste-audit');await fill('html',fixture);await submit();
 await p.getByRole('heading',{name:'Audit results'}).waitFor();await p.getByText('Fixture SEO page',{exact:true}).waitFor();
 assert.match(await p.locator('main').innerText(),/1 of 1 images missing alt/);await click('audit-tasks');await click('nav:tasks');await p.getByText('Image alt attributes',{exact:true}).waitFor();await click('toggle-task');await p.getByText('Completed',{exact:true}).waitFor();
 await click('nav:links');await click('new-link');await fill('source','https://example.org/post');await fill('target','https://example.com/target');await fill('anchor','Manual link');await submit();
 await p.getByText('Manual link',{exact:true}).waitFor();await click('import-links');await click('choose-links');await p.locator('#file').setInputFiles({name:'links.csv',mimeType:'text/csv',buffer:Buffer.from('source,target,anchor\nhttps://example.org/new,https://example.com/target,Bulk link')});await p.getByText('Bulk link',{exact:true}).waitFor();
 // Native scan bridge is simulated with deterministic HTML; actual Android startup is tested separately.
 await p.evaluate(()=>{window.DozNative={scan(token,url,mode){const html=mode==='audit'?'<title>Fetched fixture</title><meta name="description" content="Test"><h1>Fetched</h1>':'<a href="https://example.com/target" rel="nofollow">Verified anchor</a>';setTimeout(()=>window.seoNetworkResult(token,{html,url,status:200,durationMs:100,robotsStatus:200,sitemapStatus:404,sitemapUrl:'https://example.com/sitemap.xml'}),20)}}});
 await click('verify-link');await p.getByText('Link found',{exact:true}).waitFor();await p.getByText(/Verified anchor/).waitFor();
 await click('nav:audit');await click('new-audit');await submit();await p.getByText('Fetched fixture',{exact:true}).waitFor();
 await click('menu');await p.locator('dialog [data-action="nav:gsc"]').click();await click('import-gsc');await fill('name','December');await fill('period','1–15 Dec');await p.locator('dialog [type=submit]').click();await p.locator('#file').setInputFiles({name:'performance.xlsx',mimeType:'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',buffer:Buffer.from(makeXlsx([['Query','Clicks','Impressions','Position'],['seo',4,100,3],['website',6,100,5]]))});
 await p.getByText('December',{exact:true}).waitFor();await click('view-gsc');await p.getByText('5.00%',{exact:true}).waitFor();await click('close');
 await p.evaluate(()=>delete window.DozNative);await click('nav:reports');let download=p.waitForEvent('download');await click('export-xlsx');assert.equal((await download).suggestedFilename(),'SEO-Orbit-report.xlsx');download=p.waitForEvent('download');await click('export-csv');assert.equal((await download).suggestedFilename(),'SEO-Orbit-report.csv');
 await click('nav:settings');download=p.waitForEvent('download');await click('backup');assert.match((await download).suggestedFilename(),/SEO-Orbit-backup/);
 await p.reload();await p.getByRole('heading',{name:'SEO Demo'}).waitFor();await p.screenshot({path:'tests/dashboard.png',fullPage:true});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await click('nav:audit');await p.screenshot({path:'tests/audits.png',fullPage:true});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await click('nav:links');await p.screenshot({path:'tests/backlinks.png',fullPage:true});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 assert.deepEqual(errors,[]);console.log('PASS: project setup, static HTML audit, issue tasks, backlinks CSV import, simulated native live audit & verification, GSC XLSX import, CSV/XLSX reports, backup, persistence, mobile layout, no page errors.');
}catch(e){console.error((await p.locator('body').innerText()).slice(0,4000));await p.screenshot({path:'tests/failure.png',fullPage:true}).catch(()=>{});throw e;}finally{await browser.close()}
