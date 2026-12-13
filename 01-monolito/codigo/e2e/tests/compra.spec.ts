import { expect, test } from '@playwright/test';
import { addProduct, cartTotal, registerAndLogin, toCents } from './support';

test.beforeEach(async ({ page }) => {
  await registerAndLogin(page);
});

test('el checkout rechaza datos vacios o con email mal formado', async ({ page }) => {
  await addProduct(page, 0);
  await page.goto('/checkout');

  await page.getByRole('button', { name: 'Confirmar pedido' }).click();
  await expect(page.getByText('Ingresá tu nombre.')).toBeVisible();
  await expect(page.getByText('Ingresá la dirección de envío.')).toBeVisible();

  await page.getByLabel('Email').fill('no-es-un-email');
  await expect(page.getByText('El email no es válido.')).toBeVisible();
});

async function fillAddress(page: import('@playwright/test').Page, mark: string) {
  await page.getByLabel('Nombre').fill('Ana');
  await page.getByLabel('Apellido').fill(`Perez${mark}`);
  await page.getByLabel('Email').fill(`ana${mark}@example.com`);
  await page.getByLabel('Dirección', { exact: true }).fill(`Calle ${mark}`);
}

test('compra completa: elegir, checkout, generar el pedido y verlo en mis pedidos', async ({ page }) => {
  const mark = Date.now().toString();
  const first = await addProduct(page, 0);
  const second = await addProduct(page, 1);
  await page.goto('/cart');
  const total = await cartTotal(page);
  expect(total).toBe(first.cents + second.cents);

  await page.getByRole('link', { name: 'Finalizar compra' }).click();
  await fillAddress(page, mark);
  await page.getByRole('button', { name: 'Confirmar pedido' }).click();

  await expect(page.getByRole('heading', { name: 'Pedido confirmado' })).toBeVisible();
  expect(await cartTotal(page)).toBe(total);
  await expect(page.getByText(`Perez${mark}`)).toBeVisible();

  await page.getByRole('link', { name: 'Mis pedidos' }).click();
  await expect(page.locator('main table tbody tr')).toHaveCount(1);

  // Con microservicios el carrito se vacia por evento, un instante despues del pedido: recargar hasta verlo vacio.
  await expect(async () => {
    await page.goto('/cart');
    await expect(page.getByText('Tu carrito está vacío.')).toBeVisible({ timeout: 1000 });
  }).toPass({ timeout: 15000 });
});

test('si la respuesta del checkout se pierde, reintentar no duplica el pedido', async ({ page }) => {
  const mark = Date.now().toString();
  await addProduct(page, 0);
  await page.goto('/checkout');
  await fillAddress(page, mark);

  // La primera vez el servidor procesa el pedido pero el navegador nunca recibe la respuesta.
  let dropped = false;
  await page.route('**/api/v1/orders', async (route) => {
    if (route.request().method() === 'POST' && !dropped) {
      dropped = true;
      await route.fetch();
      await route.abort('connectionreset');
      return;
    }
    await route.continue();
  });

  await page.getByRole('button', { name: 'Confirmar pedido' }).click();
  await expect(page.getByRole('alert')).toBeVisible();

  await page.getByRole('button', { name: 'Confirmar pedido' }).click();
  await expect(page.getByRole('heading', { name: 'Pedido confirmado' })).toBeVisible();

  await page.goto('/orders');
  await expect(page.locator('main table tbody tr')).toHaveCount(1);
});

test('un pedido ajeno no se puede ver: devuelve no encontrado', async ({ page }) => {
  await page.goto('/orders/00000000-0000-0000-0000-000000000000');
  await expect(page.getByText('No encontramos ese pedido.')).toBeVisible();
});
