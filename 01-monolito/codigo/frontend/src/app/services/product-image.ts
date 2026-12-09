import { Product } from '../models/shop.model';

/**
 * El catalogo guarda un nombre de archivo (product1.png). Las ilustraciones del front son SVG en
 * /images/products/: hasta tener fotos reales se sirve la ilustracion con el mismo nombre base.
 */
export function productImage(product: Product): string {
  const base = product.imageUrl.replace(/^.*\//, '').replace(/\.[a-z0-9]+$/i, '');
  return `/images/products/${base}.svg`;
}
