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
test('Północ w Polsce zimą i latem',()=>{
  assert.equal(dayOf(new Date("2026-12-10T23:00:00Z")),"2026-12-11");
  assert.equal(dayOf(new Date("2026-07-10T22:00:00Z")),"2026-07-11");
});
test('Wpisy, uprawnienia, potwierdzenia i oceny',async()=>{
  const send=(uid,data)=>run({auth:uid?{uid,token:{name:"User"}}:null,data:{id:'w1',...data}});
  const report={action:'price',prices:{PB95:638,ON:655,LPG:300},day:dayOf(new Date())};
  await assert.rejects(send(null,report));
  await assert.rejects(send('a',{...report,day:"2020-01-01"}));
  await send('a',report);
  await assert.rejects(send('a',report));
  const station=()=>docs.get('stations/w1');
  const vote={action:'vote',revision:station().revision,vote:'confirm'};
  await assert.rejects(send('a',vote));
  await send('b',vote);
  await assert.rejects(send('b',vote));
  assert.equal(station().confirmations,1);
  await send('a',{...report,revision:vote.revision,noLpg:true});
  assert.equal(station().confirmations,0);
  assert.equal(station().prices.LPG,undefined);
  await assert.rejects(send('c',vote));
  await send('c',{...vote,revision:station().revision,vote:'error'});
  assert.equal(docs.get('stationState/w1').errors,1);
  const review={action:'review',service:5,cleanliness:4,queues:3,text:"OK"};
  await send('b',review);
  await send('c',{...review,service:1});
  await send('b',{...review,service:3});
  assert.equal(station().ratings.count,2);
  assert.equal(station().ratings.service,2);
  assert.equal(station().ratings.comments.length,2);
});