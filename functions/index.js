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
// Cena litra w groszach: od 1,00 do 20,00 zł. Odrzuca literówki i oczywiste nadużycia.
function price(n) {
  return Number.isInteger(n) && n>=100 && n<=2000;
}
function photoBytes(data) {
  if(!data) return null;
  check(typeof data==="string" && data.length<=400000,"Zdjęcie jest za duże.");
  const bytes=Buffer.from(data,"base64");
  check(bytes.length>=4 && bytes[0]===255 && bytes[1]===216 &&
    bytes.at(-2)===255 && bytes.at(-1)===217,"Niepoprawny plik JPEG.");
  return bytes;
}
const required=[["PB95","benzyny 95"],["ON","diesla"],["LPG","LPG"]];
// Paliwa oznaczone w formularzu jako „Brak na tej stacji”.
function missingFuels(input) {
  const list=input==null?[]:input;
  check(Array.isArray(list) && list.every(key=>required.some(([fuel])=>fuel===key)),"Niepoprawna lista brakujących paliw.");
  return required.map(([fuel])=>fuel).filter(fuel=>list.includes(fuel));
}
function prices(input,missing) {
  check(input && typeof input==="object","Podaj ceny paliw.");
  const out={};
  for(const [key,label] of required) {
    if(missing.includes(key)) continue;
    check(price(input[key]),"Podaj cenę "+label+" od 1,00 do 20,00 zł albo zaznacz brak tego paliwa.");
    out[key]=input[key];
  }
  for(const [key,label] of [["PB98","benzyny 98"],["ON_PLUS","diesla ON+"]]) {
    if(input[key]==null) continue;
    check(price(input[key]),"Sprawdź cenę "+label+" (od 1,00 do 20,00 zł).");
    out[key]=input[key];
  }
  check(Object.keys(out).length>0,"Podaj cenę co najmniej jednego paliwa.");
  return out;
}
function sameReport(old,values,missing) {
  const before=old.prices||{}, keys=Object.keys(values);
  return keys.length===Object.keys(before).length && keys.every(key=>before[key]===values[key]) &&
    missing.join()===(old.unavailable||[]).join();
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
      const photo=photoBytes(d.photo);
      const missing=missingFuels(d.unavailable);
      const values=prices(d.prices,missing);
      const ownPhoto=record.collection("files").doc("board");
      const publicPhoto=station.collection("photos").doc("board");
      const shown=(await tx.get(publicPhoto)).data();
      const oldPhoto=old?.hasPhoto?(await tx.get(ownPhoto)).data()?.photo:null;
      const samePhoto=!!photo && !!oldPhoto && photo.equals(Buffer.from(oldPhoto));
      const ownShown=!!old?.hasPhoto && shown?.revision===old.revision;
      // Ktoś dodał już nowszy wpis, a ta edycja nie zmienia cen: cennik stacji zostaje bez zmian.
      const keepStation=!!old && !!s.revision && s.revision!==old.revision && sameReport(old,values,missing);
      const report={prices:values,updatedAt:timestamp(),author,
          unavailable:missing,revision:key};
      tx.set(record,{...report,id,day:today,kind:"price",hasPhoto:!!photo});
      if(photo){
        tx.set(ownPhoto,{photo});
        // Niezmienione zdjęcie nie zastępuje nowszego zdjęcia innej osoby.
        if(ownShown && samePhoto) tx.set(publicPhoto,{...shown,revision:key});
        else if(!samePhoto) tx.set(publicPhoto,{photo,revision:key,author,updatedAt:timestamp()});
      }else{
        tx.delete(ownPhoto);
        // Usuń zdjęcie publiczne tylko wtedy, gdy dodał je ten sam wpis.
        if(ownShown) tx.delete(publicPhoto);
      }
      // Zastąp cały cennik, aby usunąć ceny pominięte w nowym wpisie.
      if(!keepStation) tx.set(station,report,{mergeFields:Object.keys(report)});
    }else throw new HttpsError("invalid-argument","Nieznana operacja.");
  });
  return {ok:true};
});
