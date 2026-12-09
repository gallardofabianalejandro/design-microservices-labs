import { Routes } from '@angular/router';
import { authGuard } from './guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    title: 'Productos',
    loadComponent: () => import('./pages/products/products').then((m) => m.Products),
  },
  { path: 'login', title: 'Ingresar', loadComponent: () => import('./pages/login/login').then((m) => m.Login) },
  {
    path: 'register',
    title: 'Crear cuenta',
    loadComponent: () => import('./pages/register/register').then((m) => m.Register),
  },
  {
    path: 'cart',
    title: 'Carrito',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/cart/cart').then((m) => m.CartPage),
  },
  {
    path: 'checkout',
    title: 'Finalizar compra',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/checkout/checkout').then((m) => m.Checkout),
  },
  {
    path: 'orders',
    title: 'Mis pedidos',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/orders/orders').then((m) => m.Orders),
  },
  {
    path: 'orders/:id',
    title: 'Pedido',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/order-detail/order-detail').then((m) => m.OrderDetail),
  },
  {
    path: 'forbidden',
    title: 'Sin permiso',
    loadComponent: () => import('./pages/forbidden/forbidden').then((m) => m.Forbidden),
  },
  {
    path: 'server-error',
    title: 'Error del servidor',
    loadComponent: () => import('./pages/server-error/server-error').then((m) => m.ServerError),
  },
  {
    path: '**',
    title: 'Página no encontrada',
    loadComponent: () => import('./pages/not-found/not-found').then((m) => m.NotFound),
  },
];
