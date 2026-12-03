#!/usr/bin/env node
/**
 * Comprobación contra el regreso al patrón anterior de las acciones sobre un registro (spec `action-feedback`,
 * «Las pantallas de acciones no vuelven al patrón anterior»; punto 14 de docs/frontend_conventions.md).
 *
 * Una pantalla cubierta no puede:
 *  - pedir un motivo con un `<textarea` en su plantilla: el motivo se pide en el diálogo de acción;
 *  - informar el resultado con una señal `message`, `success`, `formMessage` o `reasonError`: se informa con un toast;
 *  - usar `window.prompt` ni `window.confirm`.
 *
 * Lo que sí se queda en la pantalla (`loadError`, el campo de un formulario que no es un motivo) no se marca.
 * Para cubrir una pantalla nueva, agrégala a `COVERED_SCREENS`. Si una pantalla cubierta necesita de verdad un
 * `<textarea` que no es un motivo, agrega una excepción en `EXCEPTIONS` con su razón.
 */
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

/** Las pantallas cubiertas, como carpetas relativas a `src/app`. Un solo lugar: aquí se agregan las nuevas. */
export const COVERED_SCREENS = [
  'features/admin/pages/users',
  'features/admin/pages/reports',
  'features/admin/pages/offers',
  'features/admin/pages/company-verifications',
  'features/admin/pages/categories',
];

/**
 * Excepciones declaradas: `{ file, rule, reason }` con `file` relativo a `src/app`. Ninguna hoy: en las pantallas
 * cubiertas todo `<textarea` es un motivo y ninguna señal de mensaje es legítima.
 */
export const EXCEPTIONS = [];

const TEMPLATE_RULES = [
  {
    rule: 'textarea-outside-dialog',
    pattern: /<textarea\b/,
    help: 'el motivo se pide en el diálogo de acción (ActionDialogService), no con un textarea de la pantalla',
  },
];

const COMPONENT_RULES = [
  {
    rule: 'fixed-result-signal',
    pattern: /\b(?:message|success|formMessage|reasonError)\s*=\s*signal\b/,
    help: 'el resultado de una operación se informa con un toast (ToastService), no con una señal de mensaje fijo',
  },
  {
    rule: 'browser-dialog',
    pattern: /\bwindow\s*\.\s*(?:prompt|confirm)\s*\(/,
    help: 'usa el diálogo de acción en lugar de window.prompt o window.confirm',
  },
];

/** Una línea de comentario no cuenta: los comentarios explican por qué ya no existe el patrón anterior. */
const isComment = (line) => /^\s*(?:\/\/|\/\*|\*)/.test(line);

/**
 * Las violaciones de un archivo. `kind` es `template` (el `.html`) o `component` (el `.ts`, sin sus pruebas).
 * @returns {{ line: number, rule: string, help: string, text: string }[]}
 */
export function findViolations(source, kind) {
  const rules = kind === 'template' ? TEMPLATE_RULES : COMPONENT_RULES;
  const violations = [];
  source.split(/\r?\n/).forEach((text, index) => {
    if (kind === 'component' && isComment(text)) return;
    for (const { rule, pattern, help } of rules) {
      if (pattern.test(text)) violations.push({ line: index + 1, rule, help, text: text.trim() });
    }
  });
  return violations;
}

/** Los archivos que se comprueban de una pantalla: sus plantillas y sus componentes, sin las pruebas. */
function filesOf(directory) {
  if (!existsSync(directory)) return [];
  return readdirSync(directory)
    .filter((name) => name.endsWith('.html') || (name.endsWith('.ts') && !name.endsWith('.spec.ts')))
    .map((name) => ({ path: join(directory, name), kind: name.endsWith('.html') ? 'template' : 'component' }));
}

/**
 * Comprueba las pantallas cubiertas bajo `appRoot` (`src/app`) y devuelve las violaciones con su archivo.
 * Una pantalla cubierta cuya carpeta no existe es un error: la lista quedó desactualizada.
 */
export function checkScreens({ appRoot, screens = COVERED_SCREENS, exceptions = EXCEPTIONS }) {
  const violations = [];
  for (const screen of screens) {
    const directory = join(appRoot, screen);
    if (!existsSync(directory)) {
      violations.push({ file: screen, line: 0, rule: 'missing-screen', help: 'la pantalla cubierta no existe: actualiza COVERED_SCREENS', text: '' });
      continue;
    }
    for (const { path, kind } of filesOf(directory)) {
      const file = relative(appRoot, path).split('\\').join('/');
      for (const violation of findViolations(readFileSync(path, 'utf8'), kind)) {
        if (exceptions.some((item) => item.file === file && item.rule === violation.rule)) continue;
        violations.push({ file, ...violation });
      }
    }
  }
  return violations;
}

/** Ejecuta la comprobación sobre `src/app` y termina con un código distinto de cero si hay violaciones. */
function main() {
  const here = dirname(fileURLToPath(import.meta.url));
  const violations = checkScreens({ appRoot: join(here, '..', 'src', 'app') });
  if (violations.length === 0) {
    console.log(`check-action-feedback: ${COVERED_SCREENS.length} pantallas sin el patrón anterior.`);
    return;
  }
  console.error('check-action-feedback: se encontró el patrón anterior de acciones sobre un registro:\n');
  for (const { file, line, rule, help, text } of violations) {
    console.error(`  src/app/${file}:${line}  [${rule}]  ${help}${text ? `\n      ${text}` : ''}`);
  }
  console.error('\nVer el punto 14 de docs/frontend_conventions.md y el spec action-feedback.');
  process.exitCode = 1;
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) main();
