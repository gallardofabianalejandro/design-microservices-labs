import { expect, test } from '@playwright/test';
import { addProduct, cartRow, cartTotal, productCards, registerAndLogin } from './support';

test.beforeEach(async ({ page }) => {
  await registerAndLogin(page);
});

test('lista los 9 productos con nombre y precio', async ({ page }) => {
  await page.goto('/');
  await expect(productCards(page)).toHaveCount(9);
  await expect(productCards(page).first().locator('strong')).toHaveText(/^USD \d+\.\d{2}$/);
});

test('agrega dos productos sin salir del catalogo y el carrito suma el total', async ({ page }) => {
  const first = await addProduct(page, 0);
  const second = await addProduct(page, 1);
  await expect(page).toHaveURL(/\/$/);

  await page.getByRole('link', { name: /^Carrito/ }).click();
  await expect(cartRow(page, first.name)).toBeVisible();
  await expect(cartRow(page, second.name)).toBeVisible();
  expect(await cartTotal(page)).toBe(first.cents + second.cents);
});

test('cambia la cantidad, quita un item y queda vacio', async ({ page }) => {
  const product = await addProduct(page, 0);
  await page.goto('/cart');

  const quantity = cartRow(page, product.name).locator('td.num').nth(1);
  await cartRow(page, product.name).getByRole('button', { name: /Agregar una unidad/ }).click();
  await expect(quantity).toContainText('2');
  await cartRow(page, product.name).getByRole('button', { name: /Agregar una unidad/ }).click();
  await expect(quantity).toContainText('3');
  expect(await cartTotal(page)).toBe(product.cents * 3);

  await cartRow(page, product.name).getByRole('button', { name: 'Quitar', exact: true }).click();
  await expect(page.getByText('Tu carrito está vacío.')).toBeVisible();
  await expect(page.getByRole('link', { name: 'Finalizar compra' })).toHaveCount(0);
});

test('el carrito persiste al recargar la pagina', async ({ page }) => {
  const product = await addProduct(page, 2);
  await page.reload();
  await page.goto('/cart');
  await expect(cartRow(page, product.name)).toBeVisible();
});

test('con el carrito vacio el checkout no ofrece comprar', async ({ page }) => {
  await page.goto('/checkout');
  await expect(page.getByText('No hay nada para comprar.')).toBeVisible();
});

test('dos pestañas: la que quedo vieja se actualiza y avisa en vez de pisar el cambio', async ({ page, context }) => {
  const product = await addProduct(page, 0);
  await page.goto('/cart');
  const other = await context.newPage();
  await other.goto('/cart');
  await expect(cartRow(other, product.name)).toBeVisible();

  await cartRow(page, product.name).getByRole('button', { name: /Agregar una unidad/ }).click();
  await expect(cartRow(page, product.name)).toContainText('2');

  await cartRow(other, product.name).getByRole('button', { name: /Agregar una unidad/ }).click();
  await expect(other.getByRole('alert')).toContainText('Tu carrito cambió');
  await expect(cartRow(other, product.name)).toContainText('2');
});
