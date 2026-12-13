import { expect, test } from '@playwright/test';
import { login, newUser, PASSWORD, registerAndLogin } from './support';

test('sin sesion, el carrito manda al login', async ({ page }) => {
  await page.goto('/cart');
  await expect(page).toHaveURL(/\/login/);
});

test('con contraseña incorrecta muestra el error', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel('Usuario').fill('nadie');
  await page.getByLabel('Contraseña').fill('incorrecta');
  await page.getByRole('button', { name: 'Ingresar' }).click();
  await expect(page.getByText('Usuario o contraseña incorrectos.')).toBeVisible();
});

test('registro desde la pantalla, ingreso y la sesion sobrevive a recargar', async ({ page }) => {
  const username = newUser();
  await page.goto('/register');
  await page.getByLabel('Usuario').fill(username);
  await page.getByLabel('Contraseña').fill(PASSWORD);
  await page.getByRole('button', { name: 'Registrarse' }).click();
  await expect(page).toHaveURL(/\/login/);
  await login(page, username);
  await expect(page.locator('.user-chip')).toContainText(username);

  await page.reload();
  await expect(page.locator('.user-chip')).toContainText(username);
});

test('salir cierra la sesion y el carrito vuelve a pedir login', async ({ page }) => {
  await registerAndLogin(page);
  await Promise.all([
    page.waitForResponse((r) => r.url().includes('/api/auth/logout')),
    page.getByRole('button', { name: 'Salir' }).click(),
  ]);
  await page.goto('/cart');
  await expect(page).toHaveURL(/\/login/);
});
