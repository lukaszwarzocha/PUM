const {onCall,HttpsError} = require("firebase-functions/v2/https");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore,FieldValue} = require("firebase-admin/firestore");
const fs = require("node:fs");
initializeApp();
const db = getFirestore();
const stations = new Set(fs.readFileSync(__dirname+"/catalog/stations.tsv","utf8")
  .trim().split(/\r?\n/).map(line=>line.split("\t")[0]));
const dayOf = date => new Intl.DateTimeFormat("sv-SE",{
  timeZone:"Europe/Warsaw",year:"numeric",month:"2-digit",day:"2-digit"
}).format(date);
const timestamp = () => FieldValue.serverTimestamp();
function check(ok,msg) {
  if(!ok) throw new HttpsError("failed-precondition",msg);
}
function number(n,max=9999) {
  return Number.isInteger(n) && n>0 && n<=max;
}
// Cena litra w groszach: od 1,00 do 20,00 zł. Odrzuca literówki i oczywiste nadużycia.
function price(n) {
  return Number.isInteger(n) && n>=100 && n<=2000;
}
function prices(input,noGas) {
  check(input && price(input.PB95) && price(input.ON),"Podaj ceny benzyny 95 i diesla od 1,00 do 20,00 zł.");
  const out={PB95:input.PB95,ON:input.ON};
  if(!noGas) {
    check(price(input.LPG),"Podaj cenę LPG od 1,00 do 20,00 zł albo zaznacz brak LPG.");
    out.LPG=input.LPG;
  }
  for(const [key,label] of [["PB98","benzyny 98"],["ON_PLUS","diesla ON+"]]) {
    if(input[key]==null) continue;
    check(price(input[key]),"Sprawdź cenę "+label+" (od 1,00 do 20,00 zł).");
    out[key]=input[key];
  }
  return out;
}
function photoBytes(data) {
  if(!data) return null;
  check(typeof data==="string" && data.length<=400000,"Zdjęcie jest za duże.");
  const bytes=Buffer.from(data,"base64");
  check(bytes.length>=4 && bytes[0]===255 && bytes[1]===216 &&
    bytes.at(-2)===255 && bytes.at(-1)===217,"Niepoprawny plik JPEG.");
  return bytes;
}
exports.community=onCall({region:"us-central1"},async request=>{
  if(!request.auth) throw new HttpsError("unauthenticated","Zaloguj się.");
  const uid=request.auth.uid;
  const name=String(request.auth.token.name||"Kierowca");
  const author=/^[\p{L}\p{N}_]{3,20}$/u.test(name)?name:"Kierowca";
  const d=request.data||{}, id=d.id;
  check(typeof id==="string" && /^[\w-]{1,120}$/.test(id),"Niepoprawny identyfikator stacji.");
  const station=db.collection("stations").doc(id);
  const mine=db.collection("profiles").doc(uid).collection("activity");
  const privateState=db.collection("stationState").doc(id);
  const key=db.collection("events").doc().id;
  await db.runTransaction(async tx=>{
    const today=dayOf(new Date());
    const snapshot=await tx.get(station);
    const s=snapshot.data()||{};
    check(stations.has(id) || snapshot.exists,"Nie znaleziono stacji.");
    if(d.action==="price"){
      check(d.day===today,"Zmienił się dzień. Otwórz formularz ponownie.");
      const record=mine.doc("p_"+id+"_"+today);
      const old=(await tx.get(record)).data();
      check((old?.revision||"")===(d.revision||""),"Wpis już się zmienił. Otwórz go ponownie.");
      const values=prices(d.prices,d.noLpg===true);
      const photo=photoBytes(d.photo);
      const report={prices:values,updatedAt:timestamp(),author,confirmations:0,errors:0,
          unavailable:d.noLpg===true?["LPG"]:[],revision:key,hasPhoto:!!photo};
      tx.set(record,{...report,id,day:today,kind:"price"});
      const ownPhoto=record.collection("files").doc("board");
      const publicPhoto=station.collection("photos").doc("board");
      if(photo){
        tx.set(ownPhoto,{photo});
        tx.set(publicPhoto,{photo,revision:key});
      }else{
        tx.delete(ownPhoto);
        tx.delete(publicPhoto);
      }
      tx.set(privateState,{owner:uid,revision:key,errors:0},{merge:true});
      // Zastąp cały cennik, aby usunąć ceny pominięte w nowym wpisie.
      tx.set(station,report,{mergeFields:Object.keys(report)});
    }else if(d.action==="vote"){
      const state=(await tx.get(privateState)).data();
      check(s.revision && s.revision===d.revision && state?.revision===s.revision,
        "Wpis się zmienił lub nie ma autora. Odśwież szczegóły.");
      check(state.owner!==uid,"Nie możesz weryfikować własnej ceny.");
      const vote=mine.doc("v_"+s.revision);
      check(!(await tx.get(vote)).exists,"Ten wpis został już zweryfikowany przez Ciebie.");
      check(["confirm","error"].includes(d.vote),"Wybierz rodzaj zgłoszenia.");
      tx.set(vote,{kind:d.vote,id,revision:s.revision,updatedAt:timestamp(),prices:s.prices});
      if(d.vote==="confirm")tx.update(station,{confirmations:FieldValue.increment(1)});
      else{
        tx.update(privateState,{errors:FieldValue.increment(1)});
        tx.update(station,{errors:FieldValue.increment(1)});
      }
    }else if(d.action==="review"){
      const fields=["service","cleanliness","queues"];
      check(fields.every(f=>number(d[f],5)),"Oceń każdą kategorię od 1 do 5.");
      check(typeof d.text==="string" && d.text.length<=500,"Komentarz może mieć do 500 znaków.");
      const record=mine.doc("r_"+id);
      const prior=(await tx.get(record)).data();
      const values=Object.fromEntries(fields.map(f=>[f,d[f]]));
      const stars=Math.round(fields.reduce((a,f)=>a+d[f],0)/3);
      const prev=s.ratings || {count:0};
      const count=prev.count+(prior?0:1);
      const commentId=prior?.commentId||key;
      const comments=(prev.comments||[]).filter(c=>c.id!==commentId);
      if(d.text.trim())comments.unshift({id:commentId,author,stars,text:d.text.trim()});
      const ratings={count,comments:comments.slice(0,10)};
      for(const f of fields)ratings[f]=((prev[f]||0)*prev.count-(prior?.[f]||0)+d[f])/count;
      tx.set(record,{...values,kind:"review",id,commentId,text:d.text.trim(),stars,updatedAt:timestamp()});
      tx.set(station,{ratings},{mergeFields:["ratings"]});
    }else throw new HttpsError("invalid-argument","Nieznana operacja.");
  });
  return {ok:true};
});
