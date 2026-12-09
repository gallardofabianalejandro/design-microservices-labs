import { Product } from '../models/shop.model';
import { productImage } from './product-image';

const product = (imageUrl: string): Product => ({
  id: 1,
  name: 'x',
  description: '',
  price: '1.00',
  currency: 'USD',
  imageUrl,
});

describe('productImage', () => {
  it('productImage_whenPng_thenServesTheSvgWithTheSameName', () => {
    expect(productImage(product('product3.png'))).toBe('/images/products/product3.svg');
  });

  it('productImage_whenUrlHasFolders_thenKeepsOnlyTheFileName', () => {
    expect(productImage(product('/img/catalog/product7.jpg'))).toBe('/images/products/product7.svg');
  });
});
