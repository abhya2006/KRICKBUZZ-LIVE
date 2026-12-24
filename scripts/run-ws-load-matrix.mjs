import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const target = fileURLToPath(new URL('./measure-stream.mjs', import.meta.url));
const matrix = [50, 100, 250, 500];
const results = [];

for (const clients of matrix) {
  console.log(`\n=== WebSocket load: ${clients} clients ===`);
  const result = await new Promise(resolve => {
    const child = spawn(process.execPath, [target], {
      stdio: 'inherit',
      env: { ...process.env, CLIENTS: String(clients) },
    });
    child.on('error', error => resolve({ clients, code: -1, error: error.message }));
    child.on('exit', code => resolve({ clients, code: code ?? -1 }));
  });
  results.push(result);
}

console.log('\nLoad matrix summary:', JSON.stringify(results, null, 2));
if (results.some(result => result.code !== 0)) process.exitCode = 1;
