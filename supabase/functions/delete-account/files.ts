// Borrado de los archivos de una persona en Storage, aparte para poder probarlo sin servidor.

/** Lo mínimo de la API de Storage que se usa (lo cumple SupabaseClient). */
export interface StorageLike {
  storage: {
    from(bucket: string): {
      list(prefix: string, options: { limit: number; offset: number }): Promise<{
        data: { name: string; id: string | null }[] | null;
        error: { message: string } | null;
      }>;
      remove(paths: string[]): Promise<{ error: { message: string } | null }>;
    };
  };
}

export const BUCKETS = ["proofs"];

/** Lista recursiva de archivos bajo `prefix` (las carpetas vienen con id null). */
export async function listFiles(client: StorageLike, bucket: string, prefix: string): Promise<string[]> {
  const files: string[] = [];
  const pageSize = 1000;
  for (let offset = 0; ; offset += pageSize) {
    const { data, error } = await client.storage.from(bucket).list(prefix, { limit: pageSize, offset });
    if (error) throw new Error(`No se pudo listar ${bucket}/${prefix}: ${error.message}`);
    for (const entry of data ?? []) {
      const path = `${prefix}/${entry.name}`;
      if (entry.id === null) files.push(...await listFiles(client, bucket, path));
      else files.push(path);
    }
    if (!data || data.length < pageSize) return files;
  }
}

export async function removeUserFiles(client: StorageLike, userId: string, buckets: string[] = BUCKETS): Promise<number> {
  let removed = 0;
  for (const bucket of buckets) {
    const files = await listFiles(client, bucket, userId);
    for (let i = 0; i < files.length; i += 100) {
      const batch = files.slice(i, i + 100);
      const { error } = await client.storage.from(bucket).remove(batch);
      if (error) throw new Error(`No se pudieron borrar archivos de ${bucket}: ${error.message}`);
      removed += batch.length;
    }
  }
  return removed;
}

