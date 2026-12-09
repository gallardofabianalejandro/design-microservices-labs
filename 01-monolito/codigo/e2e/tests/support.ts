import { expect, type Locator, type Page } from '@playwright/test';

export const PASSWORD = 's3cret-pass';

export function newUser(): string {
  return `e2e${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`;
}

/** Crea la cuenta por API (rapido) e inicia sesion por la pantalla de login, como lo haria una persona. */
export async function registerAndLogin(page: Page): Promise<string> {
  const username = newUser();
  const created = await page.request.post('/api/auth/register', { data: { username, password: PASSWORD } });
  expect(created.status()).toBe(201);
  await login(page, username);
  return username;
}

export async function login(page: Page, username: string, password = PASSWORD): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Usuario').fill(username);
  await page.getByLabel('Contraseña').fill(password);
  await page.getByRole('button', { name: 'Ingresar' }).click();
  await expect(page.getByRole('button', { name: 'Salir' })).toBeVisible();
}

export function productCards(page: Page): Locator {
  return page.locator('main article.feature');
}

export const toCents = (text: string): number => Math.round(Number(text.replace(/[^0-9.]/g, '')) * 100);

/** Agrega el producto n-esimo del catalogo y espera a que el carrito del navbar lo refleje. */
export async function addProduct(page: Page, index: number): Promise<{ name: string; cents: number }> {
  await page.goto('/');
  const card = productCards(page).nth(index);
  await expect(card).toBeVisible();
  const name = (await card.locator('h3').innerText()).trim();
  const cents = toCents(await card.locator('strong').innerText());
  const before = await cartCount(page);
  await card.getByRole('button', { name: /Agregar/ }).click();
  await expect(page.getByRole('link', { name: /^Carrito/ })).toHaveText(`Carrito (${before + 1})`);
  return { name, cents };
}

export async function cartCount(page: Page): Promise<number> {
  const text = await page.getByRole('link', { name: /^Carrito/ }).innerText();
  return Number(/\((\d+)\)/.exec(text)?.[1] ?? 0);
}

export const cartRow = (page: Page, name: string): Locator => page.locator('main table tbody tr').filter({ hasText: name });

export async function cartTotal(page: Page): Promise<number> {
  return toCents((await page.getByText(/^Total:/).first().innerText()).replace('Total:', ''));
}
