import sys
import time
sys.path.insert(0, "/home/hatch/workspace/jajan-video-user/venv/lib/python3.12/site-packages")
from playwright.async_api import async_playwright

NOW = int(time.time() * 1000)
FUTURE = NOW + 300 * 86400000

def prod(pid, name, price=10000, stock=10):
    return {"id": pid, "name": name, "sku": "SEB-0001", "barcode": "2000000000017", "catId": "c1",
            "price": price, "cost": 8000, "stock": stock, "unit": "pcs", "emoji": "📦", "img": "", "_u": NOW - 90000000}

OLD_TX = {"id": "txlama", "ts": NOW - 86400000, "items": [{"id": "p1", "name": "Naget Ayam", "qty": 1, "price": 10000}],
          "subtotal": 10000, "discount": 0, "total": 10000, "pay": "Tunai", "cash": 10000, "change": 0}

def server_main(txs):
    return {"settings": {"shopName": "Toko Server", "createdAt": NOW - 30 * 86400000, "planUntil": FUTURE,
                         "splitV": 1, "ownerEmail": "uji@toko.id"},
            "categories": [{"id": "c1", "name": "Seblak"}], "products": [],
            "transactions": txs, "held": [], "stockMoves": [],
            "customers": [{"id": "cu1", "name": "Budi", "phone": "0812", "addr": ""}],
            "suppliers": [], "purchases": [], "expenses": [], "_updatedAt": NOW - 86400000}

STUB_JS = r"""
window.__server = {
  load: function(){ const s = JSON.parse(localStorage.getItem('TESTSERVER') || '{"main":null,"prods":{}}'); if(!s.transaksi) s.transaksi = {}; if(!s.mutasi) s.mutasi = {}; return s; },
  save: function(s){ localStorage.setItem('TESTSERVER', JSON.stringify(s)); },
  store: function(s){ localStorage.setItem('TESTSERVER', JSON.stringify(s)); }
};
window.__snaps = {};
function __colFor(name){
  const key = name === 'produk' ? 'prods' : name;
  return {
    get: async ()=>{ if(window.__netDown) throw new Error('net'); const s = window.__server.load(); const docs = Object.values(s[key] || {}).map(p=>({ id: String(p.id), data: ()=>JSON.parse(JSON.stringify(p)), ref: {id: String(p.id), col: name} })); return { empty: docs.length === 0, docs }; },
    onSnapshot: (h, e)=>{ window.__snaps[name] = h; if(name === 'produk') window.__snapProds = h; return ()=>{}; },
    doc: (id)=>({ id: String(id), col: name })
  };
}
const __prodCol = __colFor('produk');
const __docStub = {
  set: async (data)=>{ if(window.__netDown) throw new Error('net'); const s = window.__server.load(); s.main = JSON.parse(JSON.stringify(data)); window.__server.save(s); },
  update: async (data)=>{ if(window.__netDown) throw new Error('net'); const s = window.__server.load(); s.main = Object.assign({}, s.main || {}, JSON.parse(JSON.stringify(data))); window.__server.save(s); },
  get: async ()=>{ const s = window.__server.load(); return { exists: !!s.main, data: ()=>s.main }; },
  delete: async ()=>{ const s = window.__server.load(); s.main = null; s.prods = {}; s.transaksi = {}; s.mutasi = {}; window.__server.save(s); },
  onSnapshot: (h, e)=>{ window.__snapMain = h; return ()=>{}; },
  collection: (n)=>__colFor(n)
};
window.__installServer = function(){
  fbDb = {
    collection: (n)=>({ doc: (uid)=>__docStub }),
    batch: ()=>{ const ops = []; return { set: (ref, data)=>ops.push({t: 'set', id: ref.id, col: ref.col || 'produk', data}), delete: (ref)=>ops.push({t: 'del', id: ref.id, col: ref.col || 'produk'}),
      commit: async ()=>{ if(window.__netDown) throw new Error('net'); const s = window.__server.load(); ops.forEach(op=>{ const key = op.col === 'produk' ? 'prods' : op.col; if(!s[key]) s[key] = {}; if(op.t === 'set') s[key][op.id] = JSON.parse(JSON.stringify(op.data)); else delete s[key][op.id]; }); window.__server.save(s); } }; }
  };
};
window.__driveSnap = function(){
  const s = window.__server.load();
  if(window.__snapMain) window.__snapMain({ exists: !!s.main, data: ()=>s.main, metadata: {hasPendingWrites: false} });
  if(window.__snapProds) window.__snapProds({ metadata: {hasPendingWrites: false}, docChanges: ()=>[] });
  ['transaksi','mutasi'].forEach(function(n){ const h = window.__snaps[n]; if(h){ const docs = Object.values(s[n] || {}).map(function(p){ return { id: String(p.id), data: function(){ return JSON.parse(JSON.stringify(p)); } }; }); h({ metadata: {hasPendingWrites: false}, docs: docs, empty: docs.length === 0, size: docs.length, docChanges: function(){ return docs.map(function(d){ return { type: 'added', doc: d }; }); } }); } });
};
window.__loginOnline = function(uid){
  window.__installServer();
  currentUser = { uid: uid, email: 'uji@toko.id' };
  claimDbFor(uid);
  subscribeTenant(uid);
  window.__driveSnap();
};

"""
