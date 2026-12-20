const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {prices,dayOf,run,docs} = makeSimulation(fs.readFileSync(__dirname+'/index.js','utf8'));

function makeSimulation(source) {
  const docs = new Map();
  class Ref {
    constructor(path){this.path=path;this.id=path.split('/').at(-1)}
    collection(id){return new Ref(this.path+'/'+id)}
    doc(id){return new Ref(this.path+'/'+(id || String(++seq)))}
  }
  let seq=0;
  const db={
    collection:name=>new Ref(name),
    runTransaction:async callback=>callback({
      get:async ref=>({exists:docs.has(ref.path),data:()=>docs.get(ref.path)}),
      set:(ref,value,options)=>docs.set(ref.path, {...(options?docs.get(ref.path):{}),...value}),
      update:(ref,value)=>{
        const data=docs.get(ref.path);
        for(const [k,v] of Object.entries(value))data[k]=(data[k]||0)+v;
      },
      delete:ref=>docs.delete(ref.path)
    })
  };
  const modules = {
    'firebase-functions/v2/https':{onCall:(opts,fn)=>fn,HttpsError:class extends Error{constructor(c,m){super(m)}}},
    'firebase-admin/app':{initializeApp:()=>{}},
    'firebase-admin/firestore':{getFirestore:()=>db,FieldValue:{serverTimestamp:()=>1,increment:n=>n}},
    'node:fs':{readFileSync:()=>'w1\tStation'}
  };
  const api = new Function('require','exports','__dirname',source+'\nreturn {prices,dayOf,run:exports.community}')(
    k=>modules[k],{},'.');
  return {...api,docs};
}

test('Ceny i brak LPG',()=>{
  assert.throws(()=>prices({PB95:638,ON:655},false));
  assert.throws(()=>prices({PB95:0,ON:655},true));
  assert.deepEqual(prices({PB95:638,ON:655},true),{PB95:638,ON:655});
});
test('PB98 i ON+ można wpisać niezależnie, także na stacji bez LPG',()=>{
  for(const extra of [{},{PB98:689},{ON_PLUS:690},{PB98:689,ON_PLUS:690}]) {
    const base={PB95:638,ON:655,...extra};
    assert.deepEqual(prices(base,true),base);
    const all={...base,LPG:309};
    assert.deepEqual(prices(all,false),all);
  }
  assert.throws(()=>prices({PB95:638,ON_PLUS:690},true));
  for(const ON_PLUS of [0,-5,10000,6.99,"690"]) {
    assert.throws(()=>prices({PB95:638,ON:655,ON_PLUS},true),/ON[+]/);
  }
});
test('Północ w Polsce zimą i latem',()=>{
  assert.equal(dayOf(new Date("2026-12-10T23:00:00Z")),"2026-12-11");
  assert.equal(dayOf(new Date("2026-07-10T22:00:00Z")),"2026-07-11");
});
test('Wpisy, uprawnienia i edycja ceny',async()=>{
  const send=(uid,data)=>run({auth:uid?{uid,token:{name:"User"}}:null,data:{id:'w1',...data}});
  const report={action:'price',prices:{PB95:638,ON:655,LPG:300},day:dayOf(new Date())};
  await assert.rejects(send(null,report));
  await assert.rejects(send('a',{...report,day:"2020-01-01"}));
  await assert.rejects(send('a',{...report,action:'vote'}));
  await assert.rejects(send('a',{...report,action:'review'}));
  await send('a',{...report,prices:{...report.prices,ON_PLUS:690}});
  await assert.rejects(send('a',report));
  const station=()=>docs.get('stations/w1');
  assert.equal(station().prices.ON_PLUS,690);
  assert.equal(station().author,"User");
  await send('a',{...report,revision:station().revision,noLpg:true});
  assert.equal(station().prices.LPG,undefined);
  assert.equal(station().prices.ON_PLUS,undefined);
  assert.equal(station().prices.ON,655);
  assert.deepEqual(station().unavailable,["LPG"]);
});
test('Zdjęcie cennika jest opcjonalne, ale ceny są zawsze wymagane',async()=>{
  const send=(uid,data)=>run({auth:{uid,token:{name:"User"}},data:{id:'w1',...data}});
  const jpeg=Buffer.from([255,216,1,2,255,217]).toString('base64');
  const base={action:'price',day:dayOf(new Date())};
  const own='profiles/p/activity/p_w1_'+base.day;
  await assert.rejects(send('p',{...base,photo:jpeg}),/Podaj ceny/);
  await assert.rejects(send('p',{...base,prices:{PB95:700,ON:710},noLpg:true,photo:Buffer.from([1,2,3,4,5]).toString('base64')}),/JPEG/);
  await send('p',{...base,prices:{PB95:700,ON:710},noLpg:true,photo:jpeg});
  const first=docs.get(own);
  assert.equal(docs.get('stations/w1').prices.PB95,700);
  assert.equal(docs.get('stations/w1/photos/board').revision,first.revision);
  await send('p',{...base,revision:first.revision,prices:{PB95:701,ON:711},noLpg:true});
  assert.equal(docs.get('stations/w1/photos/board'),undefined);
});
test('Cena litra musi mieścić się w zakresie od 1,00 do 20,00 zł',()=>{
  for(const bad of [1,99,2001,5000])
    assert.throws(()=>prices({PB95:bad,ON:655},true),/Podaj ceny/);
  assert.throws(()=>prices({PB95:638,ON:655,LPG:50},false),/LPG/);
  assert.throws(()=>prices({PB95:638,ON:655,PB98:3000},true),/98/);
  assert.deepEqual(prices({PB95:100,ON:2000},true),{PB95:100,ON:2000});
});
