import { defineConfig, devices } from '@playwright/test';

// Sin BASE_URL levanta backend (perfil local + PostgreSQL de compose.yml) en 8089 y el front (ng serve) en 4300,
// que reenvia /api al backend igual que la regla de rewrite del Static Site en Render. Con BASE_URL prueba un despliegue.
const externalUrl = process.env.BASE_URL;
const baseURL = externalUrl || 'http://localhost:4300';
const slowMo = Number(process.env.SLOW_MO || 0);
// Angular 22 necesita Node >= 22.22 / 24.15: NODE_FRONT permite apuntar a otro binario sin tocar el PATH.
const nodeFront = process.env.NODE_FRONT || 'node';

export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: { baseURL, trace: 'retain-on-failure', screenshot: 'only-on-failure', launchOptions: { slowMo } },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: externalUrl
    ? undefined
    : [
        {
          command: 'mvn -q spring-boot:run',
          cwd: '..',
          url: 'http://localhost:8089/actuator/health',
          env: { PORT: '8089', SPRING_PROFILES_ACTIVE: 'local' },
          reuseExistingServer: false,
          timeout: 240_000,
        },
        {
          command: `"${nodeFront}" node_modules/@angular/cli/bin/ng.js serve --port 4300 --proxy-config proxy.e2e.conf.json`,
          cwd: '../frontend',
          url: 'http://localhost:4300',
          reuseExistingServer: false,
          timeout: 240_000,
        },
      ],
});
