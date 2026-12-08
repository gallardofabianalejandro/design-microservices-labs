import { expect, test } from '@playwright/test';
import { addProduct, cartRow, cartTotal, emptyCart, login, productRows, USER } from './support';

test.beforeEach(async ({ page }) => {
  await login(page);
  await emptyCart(page);
});

test('lista los 9 productos con nombre y precio', async ({ page }) => {
  await page.goto('/products');
  await expect(productRows(page)).toHaveCount(9);
  await expect(productRows(page).first().locator('td').nth(3)).toHaveText(/^\$\d+[.,]\d{2}$/);
});

test('agrega dos productos sin salir del catalogo y el carrito suma el total', async ({ page }) => {
  const first = await addProduct(page, 0);
  const second = await addProduct(page, 1);
  await expect(page).toHaveURL(/\/products$/);

  await page.getByRole('link', { name: 'Carrito' }).click();
  await expect(page.getByText(USER, { exact: true })).toBeVisible();
  await expect(cartRow(page, first.name)).toBeVisible();
  await expect(cartRow(page, second.name)).toBeVisible();
  expect(await cartTotal(page)).toBe(first.cents + second.cents);
});

test('cambia la cantidad, quita un item y queda vacio', async ({ page }) => {
  const product = await addProduct(page, 0);
  await page.goto('/cart');

  await cartRow(page, product.name).getByRole('spinbutton').fill('3');
  await cartRow(page, product.name).getByRole('button', { name: 'Actualizar' }).click();
  await expect(cartRow(page, product.name).getByRole('spinbutton')).toHaveValue('3');
  expect(await cartTotal(page)).toBe(product.cents * 3);

  await cartRow(page, product.name).getByRole('button', { name: 'Quitar' }).click();
  await expect(page.getByText('Tu carrito esta vacio')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Finalizar compra' })).toHaveCount(0);
});

test('con el carrito vacio no se puede entrar al checkout', async ({ page }) => {
  await page.goto('/checkout');
  await expect(page).toHaveURL(/\/cart$/);
});
