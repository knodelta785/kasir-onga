import asyncio, sys, os
sys.path.insert(0, "/home/hatch/workspace/jajan-video-user/venv/lib/python3.12/site-packages")
from playwright.async_api import async_playwright
from PIL import Image

SEED = r"""
()=>{
  DB.settings.shopName = 'Toko Berkah';
  delete DB.settings.planUntil;
  DB.settings.fmV = 87; DB.settings.createdAt = Date.now() - 40*86400000;
  DB.settings.autoPrint = false;
  DB.categories = [{id:'c1',name:'Sembako'},{id:'c2',name:'Minuman'},{id:'c3',name:'Frozen Food'}];
  DB.products = [{id:'p1',name:'Beras Premium 5 kg',price:68500,cost:60000,stock:18,catId:'c1',unit:'sak',emoji:'🍚',img:'',sku:'SMB-0001',barcode:''}];
  renderSub(); renderAll(); applyTheme(); gotoPage('beranda');
  return true;
}
"""

def save_jpg(raw, out):
    im = Image.open(raw).convert("RGB")
    w, h = im.size
    im2 = im.resize((390, int(h * 390 / w)), Image.LANCZOS)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    im2.save(out, "JPEG", quality=82, optimize=True)
    print(out, os.path.getsize(out))

async def main():
    async with async_playwright() as pw:
        b = await pw.chromium.launch()
        ctx = await b.new_context(viewport={"width": 390, "height": 800}, device_scale_factor=2)
        pg = await ctx.new_page()
        errs = []
        pg.on("pageerror", lambda e: errs.append(str(e)))
        await pg.goto("http://localhost:8931/index.html", wait_until="domcontentloaded")
        await pg.wait_for_timeout(2200)
        await pg.evaluate("document.getElementById('authGate').style.display = 'none';")
        await pg.evaluate(SEED)
        await pg.wait_for_timeout(500)
        await pg.evaluate("showProPromo('manual')")
        await pg.wait_for_timeout(900)
        await pg.screenshot(path="/tmp/pro96-galeri.png")
        save_jpg("/tmp/pro96-galeri.png", "/home/hatch/workspace/your_files/kasir-onga/galeri96-pro.jpg")
        await pg.evaluate("closeProPromo(); offerUpgrade('kategori')")
        await pg.wait_for_timeout(700)
        await pg.screenshot(path="/tmp/pro96-kategori-popup.png")
        save_jpg("/tmp/pro96-kategori-popup.png", "/home/hatch/workspace/your_files/kasir-onga/kategori96-popup.jpg")
        print("pageerrors:", errs[:3] if errs else "tidak ada")
        await ctx.close(); await b.close()

asyncio.run(main())
