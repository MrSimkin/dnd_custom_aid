// Applies one hosted migration to Neon, once (owner decision 2026-12-04: the agent may run the Neon
// step with the owner's key kept in a local Windows variable, never shown or shared).
//
//   node backend/scripts/apply-migration.mjs <migration.sql> <table it creates>
//
// The connection string is read only from the environment variable DND_NEON_MIGRATION_URL and is
// never printed. If the table already exists nothing is changed, so running it twice is harmless.
// All statements of the file run in one transaction: either all of them apply or none does.
import { neon } from "@neondatabase/serverless";
import { readFileSync } from "node:fs";

const [file, table] = process.argv.slice(2);
if (!file || !/^[a-z_]+$/.test(table ?? "")) {
  console.error("Uso: node backend/scripts/apply-migration.mjs <archivo.sql> <tabla_que_crea>");
  process.exit(2);
}
const url = (process.env.DND_NEON_MIGRATION_URL ?? "").trim();
if (url.length === 0) {
  console.error("Falta la variable DND_NEON_MIGRATION_URL en este equipo. No se cambió nada.");
  process.exit(2);
}

const sql = neon(url);
const exists = async () => (await sql.query(`SELECT to_regclass('public.${table}') AS t`))[0].t != null;

try {
  if (await exists()) {
    console.log(`La tabla ${table} ya estaba en Neon: no se cambió nada.`);
    process.exit(0);
  }
  const statements = readFileSync(file, "utf8")
    .replace(/--.*$/gm, "")
    .split(";")
    .map((statement) => statement.trim())
    .filter((statement) => statement.length > 0);
  await sql.transaction(statements.map((statement) => sql.query(statement)));
  console.log(
    (await exists())
      ? `Listo: la tabla ${table} quedó creada en Neon (${statements.length} instrucciones).`
      : `Algo no cuadra: la tabla ${table} no aparece después de aplicar.`,
  );
} catch (error) {
  // The driver's message names what failed in SQL; it never carries the password.
  console.error(`No se pudo aplicar: ${error?.message ?? error}`);
  process.exit(1);
}
