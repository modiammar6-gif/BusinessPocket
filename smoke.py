from playwright.sync_api import sync_playwright
from pathlib import Path
with sync_playwright() as w:
 p=w.chromium.launch(channel='chrome',args=['--no-sandbox']).new_page(viewport={'width':390,'height':840})
 p.on('pageerror',lambda e: print(e))
 p.goto(Path('src/main/assets/index.html').resolve().as_uri())
 p.set_default_timeout(1500)
 def fill(**kw):
  for k,v in kw.items():p.fill('#'+k,str(v))
 def click(t):p.get_by_text(t,exact=True).first.click()
 def sign():
  r=p.locator('#pen').bounding_box();p.mouse.move(r['x']+8,r['y']+10);p.mouse.down();p.mouse.move(r['x']+80,r['y']+40,steps=6);p.mouse.up();click('Confirm record')
 fill(shop='Test',opening=100);click('Create business');click('Stock');click('＋ New product');fill(product='Bread',price=25,cost=10,qty=3);click('Save product');click('Sell');p.click('.line');fill(tip=5);p.click('text=Review');click('Confirm record');click('Jars');fill(jarname='Goal',goal=100);click('Create jar');fill(n=20);click('Deposit');sign();click('More');click('Suppliers & checks');fill(supplier='Baker',due=50);click('Add supplier');click('Pay / check');click('Review payment');sign();p.reload();assert p.evaluate('[b.wallet,b.jars.map(j=>j.balance),b.products[0].qty,b.suppliers[0].due,b.log.length]')==[5500,[500,2000],2,0,3]
