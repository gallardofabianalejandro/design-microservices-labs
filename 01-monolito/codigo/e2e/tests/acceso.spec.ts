import { expect, test } from '@playwright/test';
import { login, USER } from './support';

test('sin sesion, el catalogo manda al login', async ({ page }) => {
  await page.goto('/products');
  await expect(page).toHaveURL(/\/login/);
});

test('con contraseña incorrecta muestra el error', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel('Usuario').fill(USER);
  await page.getByLabel('Contraseña').fill('incorrecta');
  await page.getByRole('button', { name: 'Entrar' }).click();
  await expect(page.getByText('Usuario o contraseña incorrectos.')).toBeVisible();
});

test('con la contraseña correcta se puede navegar la tienda', async ({ page }) => {
  await login(page);
  await page.goto('/products');
  await expect(page.getByRole('heading', { name: 'Productos' })).toBeVisible();
});
