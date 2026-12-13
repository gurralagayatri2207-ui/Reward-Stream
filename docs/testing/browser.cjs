// Run against a disposable local environment with a bootstrap admin.
const { chromium } = require('playwright-core');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');

(async () => {
    const browser = await chromium.launch({ executablePath: process.env.CHROME_BIN });
    try {
        const member = await browser.newPage({ viewport: { width: 375, height: 812 } });
        const admin = await browser.newPage();
        const url = 'http://127.0.0.1:' + (process.env.APP_PORT || '8080');
        for (const page of [member, admin]) {
            page.setDefaultTimeout(8000);
            await page.goto(url);
            page.on('pageerror', e => console.error(e.message));
        }
        await member.click('#toggle');
        await member.fill('[name=username]', 'buyer-' + randomUUID());
        await member.fill('[name=password]', randomUUID());
        await member.fill('[name=displayName]', 'Local test');
        await member.click('#login button:first-of-type');
        await member.waitForSelector('#points:text-is("0")');
        const id = (await member.innerText('#customer')).split(' · ')[1];
        await admin.fill('[name=username]', 'admin');
        await admin.fill('[name=password]', process.env.DEMO_ADMIN_PASSWORD);
        await admin.click('#login button:first-of-type');
        await admin.fill('[name=customerId]', id);
        await admin.fill('[name=externalTransactionId]', randomUUID());
        await admin.fill('[name=merchant]', 'Market');
        await admin.fill('[name=amount]', '10.25');
        await admin.click('#purchase button');
        await admin.waitForSelector('#notice:has-text("accepted")');
        for (let i=0; i<12; i++) {
            await member.click('#refresh');
            await member.waitForFunction(() => !document.querySelector('main').inert);
            if (await member.innerText('#points') === '20') break;
            await member.waitForTimeout(500);
        }
        assert.equal(await member.innerText('#points'), '20');
        assert.match(await member.innerText('#rows'), /Market/);
        await member.fill('[name=points]', '5');
        await member.click('#redeem button');
        await member.waitForSelector('#points:text-is("15")');
        await member.selectOption('#history', 'redemptions');
        await member.waitForSelector('#rows:has-text("5 pts")');
        assert.ok(await member.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
        await member.click('#logout');
        await member.waitForSelector('#login');
        console.log('Browser workflow passed');
    } finally {
        await browser.close();
    }
})().catch(e => { console.error(e.message); process.exitCode = 1; });
