import {createRequire} from 'node:module';const {chromium}=createRequire(import.meta.url)('playwright');import assert from 'node:assert/strict';import fs from 'node:fs';
const browser=await chromium.launch({...(process.env.CHROMIUM_PATH?{executablePath:process.env.CHROMIUM_PATH}:{}),headless:true,args:['--no-sandbox']});
const ctx=await browser.newContext({viewport:{width:390,height:844},deviceScaleFactor:1,isMobile:true,hasTouch:true,acceptDownloads:true});const p=await ctx.newPage();
const errors=[];p.on('pageerror',e=>errors.push(e.message));p.on('dialog',d=>d.accept());
const click=async(a,id)=>p.locator('[data-action="'+a+'"]'+(id?'[data-id="'+id+'"]':'')).first().click();const fill=async(n,v)=>p.locator('dialog [name="'+n+'"]').fill(v);const submit=async()=>{await p.locator('dialog [type=submit]').click();await p.locator('dialog').waitFor({state:'hidden'});};const go=async a=>{await click('menu');await p.locator('dialog [data-action="page:'+a+'"]').click();};
try {
 await p.goto('http://127.0.0.1:8765');await p.locator('#onboarding [name=name]').fill('Mayur Test');await p.locator('#onboarding [name=business]').fill('DOZ Test');await p.locator('#onboarding button[type=submit]').click();await p.getByText('Welcome back, Mayur!').waitFor();
 await click('page:clients');await click('new:clients');await fill('name','Demo Client');await fill('phone','+919999999999');await submit();await p.getByText('Demo Client',{exact:true}).waitFor();
 await click('page:projects');await click('new:projects');await fill('name','Social Test Project');await submit();await p.getByText('Social Test Project',{exact:true}).waitFor();await click('openProject');
 await click('new:posts');await fill('title','Test campaign post');await fill('caption','Hello world');await p.locator('dialog [name=platforms][value=Facebook]').check();await p.locator('dialog [name=platforms][value=Instagram]').check();await submit();
 await p.getByText('Test campaign post',{exact:true}).waitFor();assert.equal(await p.locator('[data-action=publish]').count(),0);
 await click('requestApproval');await click('logApproval');await p.locator('dialog').waitFor({state:'hidden'});await p.getByText('Awaiting approval',{exact:true}).last().waitFor();
 await click('decision');await fill('note','Client replied approved');await submit();await p.getByText('Approved',{exact:true}).last().waitFor();await click('schedule');await fill('date','2026-12-20T09:00');await submit();await p.getByText('Scheduled',{exact:true}).last().waitFor();
 await click('publish');await p.getByText('Published externally',{exact:true}).last().waitFor();assert.equal(await p.locator('[data-action=publish]').count(),0);
 await click('importCSV');await click('chooseCSV');await p.locator('#fileInput').setInputFiles({name:'test.csv',mimeType:'text/csv',buffer:Buffer.from('title,caption,platforms,date\nImported draft,New caption,YouTube|X,2026-12-20T09:00')});await p.getByText('Imported draft',{exact:true}).waitFor();
 await go('campaigns');await click('new:campaigns');await fill('name','December campaign');await submit();await p.getByText('December campaign',{exact:true}).waitFor();
 await go('tasks');await click('new:tasks');await fill('title','Publish video');await submit();await click('toggleTask');await p.getByText('Done',{exact:true}).waitFor();
 await go('media');await click('uploadMedia');await click('chooseMedia');await p.locator('#fileInput').setInputFiles({name:'logo.png',mimeType:'image/png',buffer:fs.readFileSync('web/icon-192.png')});await p.getByText('logo.png',{exact:true}).waitFor();
 await go('accounts');await click('new:accounts');await fill('handle','@demo');await fill('url','https://www.facebook.com/demo');await submit();await p.getByText('Not connected',{exact:true}).waitFor();
 await click('page:reports');await click('new:metrics');await fill('reach','1234');await fill('impressions','1500');await fill('engagement','25');await submit();await p.getByText('1,234',{exact:true}).waitFor();
 const download=p.waitForEvent('download');await click('exportReport');assert.match((await download).suggestedFilename(),/performance\.csv/);
 await click('page:settings');const backup=p.waitForEvent('download');await click('backup');assert.match((await backup).suggestedFilename(),/backup-.*\.json/);
 await p.reload();await p.getByText('Welcome back, Mayur!').waitFor();await p.screenshot({path:'tests/dashboard.png',fullPage:true});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await click('page:projects');await p.screenshot({path:'tests/projects.png',fullPage:true});assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await click('openProject');await p.getByText('Imported draft',{exact:true}).waitFor();await p.getByText('Test campaign post',{exact:true}).waitFor();await p.screenshot({path:'tests/posts.png',fullPage:true});
 assert.deepEqual(errors,[]);console.log('PASS: mobile onboarding, persistence, client/project creation, draft creation, approval gate, scheduling, mark published, CSV import, campaigns, tasks, media, profile records, reports, backup, no horizontal overflow, and no uncaught browser errors.');
}finally{await browser.close();}
