import { expect, test } from '@playwright/test';
import { addProduct, cartTotal, emptyCart, login, toCents, USER } from './support';

test.beforeEach(async ({ page }) => {
  await login(page);
  await emptyCart(page);
});

test('el checkout rechaza datos vacios o con email mal formado', async ({ page }) => {
  await addProduct(page, 0);
  await page.goto('/checkout');

  await page.getByRole('button', { name: 'Confirmar compra' }).click();
  await expect(page.getByText('El nombre es obligatorio')).toBeVisible();
  await expect(page.getByText('La direccion es obligatoria')).toBeVisible();

  await page.getByLabel('Email').fill('no-es-un-email');
  await page.getByRole('button', { name: 'Confirmar compra' }).click();
  await expect(page.getByText('El email no tiene un formato valido')).toBeVisible();
});

test('compra completa: elegir, checkout con mis datos, generar el pedido y verlo', async ({ page }) => {
  const mark = Date.now().toString();
  const buyer = { first: 'Ana', last: `Perez${mark}`, email: `ana${mark}@example.com`, address: `Calle ${mark}` };

  const first = await addProduct(page, 0);
  const second = await addProduct(page, 1);
  await page.goto('/cart');
  const total = await cartTotal(page);
  expect(total).toBe(first.cents + second.cents);

  await page.getByRole('button', { name: 'Finalizar compra' }).click();
  await page.getByLabel('Nombre').fill(buyer.first);
  await page.getByLabel('Apellido').fill(buyer.last);
  await page.getByLabel('Email').fill(buyer.email);
  await page.getByLabel('Direccion').fill(buyer.address);
  await page.getByRole('button', { name: 'Confirmar compra' }).click();

  await expect(page.getByRole('heading', { name: 'Gracias por tu compra' })).toBeVisible();
  expect(toCents(await page.locator('article strong').innerText())).toBe(total);

  await page.getByRole('button', { name: 'Ver pedidos' }).click();
  const order = page.locator('main table tbody tr').filter({ hasText: buyer.email });
  await expect(order).toHaveCount(1);
  await expect(order.locator('td').nth(0)).toHaveText(USER);
  expect(toCents(await order.locator('td').nth(1).innerText())).toBe(total);
  await expect(order).toContainText(buyer.last);
  await expect(order).toContainText(buyer.address);

  await page.goto('/cart');
  await expect(page.getByText('Tu carrito esta vacio')).toBeVisible();
});
