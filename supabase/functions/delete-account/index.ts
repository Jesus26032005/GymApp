// Borra la cuenta de quien llama y todos sus datos (PLAN.md §9, derecho de supresión).
//
// 1. Valida el JWT de la petición: solo puedes borrar tu propia cuenta.
// 2. Borra sus archivos del bucket `proofs` con la API de Storage (borrar filas no borra archivos).
// 3. Borra el usuario de auth.users: todas las tablas cuelgan de él con ON DELETE CASCADE.
//
// La service_role key la inyecta Supabase en el entorno de la función: nunca sale del servidor.
// Despliegue: supabase functions deploy delete-account   (verify_jwt queda activado por defecto)
import { createClient } from "npm:@supabase/supabase-js@2";
import { removeUserFiles } from "./files.ts";

const CONFIRMATION = "BORRAR";

function json(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8" },
  });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json(405, { error: "Usa POST" });

  const header = req.headers.get("Authorization") ?? "";
  if (!header.startsWith("Bearer ")) return json(401, { error: "Falta la sesión" });

  let body: { confirm?: unknown } = {};
  try {
    body = await req.json();
  } catch {
    // cuerpo vacío o no JSON: se rechaza abajo
  }
  // Evita borrados por una llamada accidental: la app envía la confirmación que escribió la persona
  if (body.confirm !== CONFIRMATION) return json(400, { error: "Falta la confirmación" });

  const url = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !serviceKey) return json(500, { error: "Función mal configurada" });

  const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });

  const { data, error } = await admin.auth.getUser(header.slice("Bearer ".length));
  if (error || !data.user) return json(401, { error: "Sesión no válida" });
  const userId = data.user.id;

  try {
    const files = await removeUserFiles(admin, userId);
    const { error: deleteError } = await admin.auth.admin.deleteUser(userId); // borrado definitivo, no soft delete
    if (deleteError) throw new Error(deleteError.message);
    console.log(JSON.stringify({ event: "account_deleted", files }));
    return json(200, { deleted: true, files });
  } catch (e) {
    console.error(JSON.stringify({ event: "account_delete_failed", message: (e as Error).message }));
    return json(500, { error: "No se pudo borrar la cuenta. Inténtalo de nuevo." });
  }
});
