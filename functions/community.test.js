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
      delete:ref=>docs.delete(ref.path)
    })
  };
  const modules = {
    'firebase-functions/v2/https':{onCall:(opts,fn)=>fn,HttpsError:class extends Error{constructor(c,m){super(m)}}},
    'firebase-admin/app':{initializeApp:()=>{}},
    'firebase-admin/firestore':{getFirestore:()=>db,FieldValue:{serverTimestamp:()=>1}},
    'node:fs':{readFileSync:()=>'w1\tStation'}
  };
  const api = new Function('require','exports','__dirname',source+'\nreturn {prices,dayOf,run:exports.community}')(
    k=>modules[k],{},'.');
  return {...api,docs};
}

test('Ceny i brak LPG',()=>{
  assert.throws(()=>prices({PB95:638,ON:655},[]),/LPG/);
  assert.throws(()=>prices({PB95:0,ON:655},['LPG']));
  assert.deepEqual(prices({PB95:638,ON:655},['LPG']),{PB95:638,ON:655});
});
test('PB98 i ON+ można wpisać niezależnie, także na stacji bez LPG',()=>{
  for(const extra of [{},{PB98:689},{ON_PLUS:690},{PB98:689,ON_PLUS:690}]) {
    const base={PB95:638,ON:655,...extra};
    assert.deepEqual(prices(base,['LPG']),base);
    const all={...base,LPG:309};
    assert.deepEqual(prices(all,[]),all);
  }
  assert.throws(()=>prices({PB95:638,ON_PLUS:690},['LPG']));
  for(const ON_PLUS of [0,-5,10000,6.99,"690"]) {
    assert.throws(()=>prices({PB95:638,ON:655,ON_PLUS},['LPG']),/ON[+]/);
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
  await assert.rejects(send('a',{...report,action:'inna'}),/Nieznana operacja/);
  await assert.rejects(send('a',{...report,id:'w999'}),/Nie znaleziono stacji/);
  await send('a',{...report,prices:{...report.prices,ON_PLUS:690}});
  await assert.rejects(send('a',report));
  const station=()=>docs.get('stations/w1');
  assert.equal(station().prices.ON_PLUS,690);
  assert.equal(station().author,"User");
  await send('a',{...report,revision:station().revision,unavailable:['LPG']});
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
  await assert.rejects(send('p',{...base,prices:{PB95:700,ON:710},unavailable:['LPG'],photo:Buffer.from([1,2,3,4,5]).toString('base64')}),/JPEG/);
  await send('p',{...base,prices:{PB95:700,ON:710},unavailable:['LPG'],photo:jpeg});
  const first=docs.get(own);
  assert.equal(docs.get('stations/w1').prices.PB95,700);
  assert.equal(docs.get('stations/w1/photos/board').revision,first.revision);
  await send('p',{...base,revision:first.revision,prices:{PB95:701,ON:711},unavailable:['LPG']});
  assert.equal(docs.get('stations/w1/photos/board'),undefined);
});
test('Cena litra musi mieścić się w zakresie od 1,00 do 20,00 zł',()=>{
  for(const bad of [1,99,2001,5000])
    assert.throws(()=>prices({PB95:bad,ON:655},['LPG']),/benzyny 95/);
  assert.throws(()=>prices({PB95:638,ON:655,LPG:50},[]),/LPG/);
  assert.throws(()=>prices({PB95:638,ON:655,PB98:3000},['LPG']),/98/);
  assert.deepEqual(prices({PB95:100,ON:2000},['LPG']),{PB95:100,ON:2000});
});
test('Stacja może nie mieć benzyny ani diesla, ale jedna cena jest wymagana',async()=>{
  assert.deepEqual(prices({LPG:300},['PB95','ON']),{LPG:300});
  assert.throws(()=>prices({},['PB95','ON','LPG']),/co najmniej jednego/);
  const send=data=>run({auth:{uid:'g',token:{name:"Gazownik"}},data:{id:'w1',action:'price',day:dayOf(new Date()),...data}});
  for(const unavailable of [['PB98'],['X'],'LPG',{}]) await assert.rejects(send({prices:{LPG:300},unavailable}),/lista/);
  await send({prices:{LPG:300},unavailable:['ON','PB95']});
  assert.deepEqual(docs.get('stations/w1').prices,{LPG:300});
  assert.deepEqual(docs.get('stations/w1').unavailable,['PB95','ON']);
});
test('Edycja starszego wpisu nie cofa nowszych cen ani zdjęcia',async()=>{
  const day=dayOf(new Date());
  const send=(uid,PB95,data={})=>run({auth:{uid,token:{name:uid}},
    data:{id:'w1',action:'price',day,prices:{PB95,ON:610},unavailable:['LPG'],...data}});
  const revision=uid=>docs.get('profiles/'+uid+'/activity/p_w1_'+day).revision;
  const photo=n=>Buffer.from([255,216,n,2,255,217]).toString('base64');
  const station=()=>docs.get('stations/w1'), board=()=>docs.get('stations/w1/photos/board');
  await send('ala',600,{photo:photo(1)});
  await send('bob',650,{photo:photo(2)});
  // Ta sama cena i to samo zdjęcie: na stacji zostaje wpis Boba.
  await send('ala',600,{photo:photo(1),revision:revision('ala')});
  assert.equal(station().author,'bob');
  assert.equal(station().prices.PB95,650);
  assert.equal(board().author,'bob');
  // Samo nowe zdjęcie: pojawia się na stacji, ale ceny się nie cofają.
  await send('ala',600,{photo:photo(3),revision:revision('ala')});
  assert.equal(station().prices.PB95,650);
  assert.equal(board().author,'ala');
  // Usunięcie własnego zdjęcia nadal działa po kilku edycjach.
  await send('ala',600,{photo:photo(3),revision:revision('ala')});
  await send('ala',600,{revision:revision('ala')});
  assert.equal(board(),undefined);
  assert.equal(station().prices.PB95,650);
  // Zmieniona cena trafia na stację jako najnowsza.
  await send('ala',640,{revision:revision('ala')});
  assert.equal(station().author,'ala');
  assert.equal(station().prices.PB95,640);
});
