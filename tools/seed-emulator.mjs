// Tylko lokalny emulator projektu demo-pum. Nie łączy się z bazą produkcyjną.
import { readFile } from "node:fs/promises";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const examples = JSON.parse(await readFile(new URL("example.json", assets), "utf8"));
const lines = (await readFile(new URL("../functions/catalog/stations.tsv", import.meta.url), "utf8")).trim().split("\n");
const url = "http://127.0.0.1:8080/v1/projects/demo-pum/databases/(default)/documents/stations";

function field(value) {
  if (typeof value === "number") return Number.isInteger(value) ? { integerValue: value } : { doubleValue: value };
  if (typeof value === "string") return { stringValue: value };
  if (Array.isArray(value)) return { arrayValue: { values: value.map(field) } };
  return { mapValue: { fields: Object.fromEntries(Object.entries(value).map(([k, v]) => [k, field(v)])) } };
}

for (const [id, data] of Object.entries(examples)) {
  const [, lat, lon, name, city, street, nearby] = lines.find(row => row.startsWith(id + "\t")).split("\t");
  const document = { ...data, lat: +lat, lon: +lon, name, street };
  if (nearby === "0") document.city = city;
  const { fields } = field(document).mapValue;
  fields.updatedAt = { timestampValue: data.updatedAt };
  const response = await fetch(url + "/" + id, {
    method: "PATCH",
    headers: { "Content-Type": "application/json", Authorization: "Bearer owner" },
    body: JSON.stringify({ fields })
  });
  if (!response.ok) throw new Error(await response.text());
  console.log("Zapisano", id, name);
}
