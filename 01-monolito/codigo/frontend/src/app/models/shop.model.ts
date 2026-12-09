export interface Page {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Product {
  id: number;
  name: string;
  description: string;
  /** Decimal como string: nunca se convierte a number para no perder exactitud. */
  price: string;
  currency: string;
  imageUrl: string;
}

export interface ProductPage extends Page {
  content: Product[];
}

export interface Line {
  productId: number;
  name: string;
  unitPrice: string;
  quantity: number;
  subtotal: string;
}

export interface Cart {
  items: Line[];
  total: string;
  currency: string;
  version: number;
}

export interface Address {
  firstName: string;
  lastName: string;
  emailAddress: string;
  addressLine: string;
}

export interface Order {
  id: string;
  items: Line[];
  total: string;
  currency: string;
  status: 'PLACED';
  createdAt: string;
  shippingAddress: Address;
}

export interface OrderSummary {
  id: string;
  total: string;
  currency: string;
  status: 'PLACED';
  createdAt: string;
}

export interface OrderPage extends Page {
  content: OrderSummary[];
}
