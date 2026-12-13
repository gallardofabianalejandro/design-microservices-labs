// Genera la clave de firma de identity (RSA 2048, PKCS#8 en base64) y la agrega a .env si falta. Uso: node tools/gen-signing-key.mjs
import { generateKeyPairSync } from 'node:crypto';
import { existsSync, readFileSync, appendFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const env = join(dirname(fileURLToPath(import.meta.url)), '..', '.env');
const current = existsSync(env) ? readFileSync(env, 'utf8') : '';
if (/^SIGNING_KEY=./m.test(current)) {
  console.log('SIGNING_KEY ya existe en .env');
} else {
  const { privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
  const body = privateKey.export({ type: 'pkcs8', format: 'der' }).toString('base64');
  appendFileSync(env, (current.endsWith('\n') || current === '' ? '' : '\n') + 'SIGNING_KEY=' + body + '\n');
  console.log('SIGNING_KEY generada en .env');
}
