import { expect, type Page } from '@playwright/test';

export const USER = process.env.E2E_USER || 'swn';
export const PASSWORD = process.env.E2E_PASSWORD || 'admin';

export async function login(page: Page) {
  await page.goto('/login');
  await page.getByLabel('Usuario').fill(USER);
  await page.getByLabel('Contraseña').fill(PASSWORD);
  await page.getByRole('button', { name: 'Entrar' }).click();
  await expect(page).not.toHaveURL(/\/login/);
}

/** El carrito vive en el servidor: cada prueba arranca vaciandolo. */
export async function emptyCart(page: Page) {
  await page.goto('/cart');
  const remove = page.getByRole('button', { name: 'Quitar' });
  for (let pending = await remove.count(); pending > 0; pending--) {
    await remove.first().click();
    await expect(remove).toHaveCount(pending - 1);
  }
}

export const productRows = (page: Page) => page.locator('main table tbody tr');

export const toCents = (text: string) => Math.round(Number(text.replace(/[^0-9.,]/g, '').replace(',', '.')) * 100);

/** Agrega el producto de esa posicion del catalogo y devuelve su nombre y precio. */
export async function addProduct(page: Page, index: number) {
  await page.goto('/products');
  const row = productRows(page).nth(index);
  const name = (await row.locator('td').nth(1).innerText()).trim();
  const cents = toCents(await row.locator('td').nth(3).innerText());
  await row.getByRole('button', { name: 'Agregar al carrito' }).click();
  await expect(page.locator('#notice')).toContainText('Producto agregado al carrito');
  return { name, cents };
}

export const cartRow = (page: Page, name: string) => productRows(page).filter({ hasText: name });
export const cartTotal = async (page: Page) => toCents(await page.locator('main table tfoot td').last().innerText());
