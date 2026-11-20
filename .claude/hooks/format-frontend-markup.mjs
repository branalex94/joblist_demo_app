// Hook PostToolUse (Edit|Write): aplica Prettier a los archivos HTML, CSS y SCSS de frontend/src.
// Lee del stdin el JSON del hook, ignora cualquier otro archivo y nunca falla la herramienta.
import { execFileSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { resolve } from 'node:path';

const MARKUP = /\/frontend\/src\/.+\.(html|css|scss)$/;

let input = '';
for await (const chunk of process.stdin) input += chunk;

let file;
try {
  const payload = JSON.parse(input);
  file = payload.tool_response?.filePath ?? payload.tool_input?.file_path;
} catch {
  process.exit(0);
}
if (typeof file !== 'string') process.exit(0);

const absolute = resolve(file);
if (!MARKUP.test(absolute.replaceAll('\\', '/')) || !existsSync(absolute)) process.exit(0);

const prettier = resolve(import.meta.dirname, '..', '..', 'frontend', 'node_modules', 'prettier', 'bin', 'prettier.cjs');
if (!existsSync(prettier)) process.exit(0);

// Con el analizador de Angular, Prettier a veces necesita una segunda pasada para estabilizar el archivo.
try {
  for (let pass = 0; pass < 2; pass++) {
    execFileSync(process.execPath, [prettier, '--write', absolute], { stdio: 'ignore' });
  }
} catch {
  // Un archivo con errores de sintaxis no debe bloquear la edición; el formato se aplicará al corregirlo.
}
