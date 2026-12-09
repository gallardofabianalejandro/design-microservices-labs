import { Component, effect, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Navbar } from './components/navbar/navbar';
import { ApiStatusService } from './services/api-status.service';
import { AuthService } from './services/auth.service';
import { CartService } from './services/cart.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Navbar],
  templateUrl: './app.html',
})
export class App {
  protected readonly status = inject(ApiStatusService);

  constructor() {
    const auth = inject(AuthService);
    const cart = inject(CartService);
    // El carrito sigue al usuario: se carga al iniciar sesion y se vacia al salir.
    effect(() => {
      if (auth.isAuthenticated()) {
        cart.load().subscribe({ error: () => undefined });
      } else {
        cart.reset();
      }
    });
  }
}
