import { defineConfig, devices } from '@playwright/test';

// Sin BASE_URL levanta la app en el puerto 8089 con el perfil local (PostgreSQL de compose.yml, que Spring Boot levanta solo).
const externalUrl = process.env.BASE_URL;
const baseURL = externalUrl || 'http://localhost:8089';
// SLOW_MO=800 frena cada accion para poder mirarla (usar con --headed).
const slowMo = Number(process.env.SLOW_MO || 0);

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
    : {
        command: 'mvn -q spring-boot:run',
        cwd: '..',
        url: `${baseURL}/actuator/health`,
        // El perfil local necesita Docker: arranca el postgres de compose.yml.
        env: { PORT: '8089', SPRING_PROFILES_ACTIVE: 'local' },
        reuseExistingServer: false,
        timeout: 240_000,
      },
});
